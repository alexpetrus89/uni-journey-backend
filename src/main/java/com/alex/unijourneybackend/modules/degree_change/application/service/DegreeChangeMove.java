package com.alex.unijourneybackend.modules.degree_change.application.service;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Evaluation;
import com.alex.unijourneybackend.modules.degree_change.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.degree_change.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination_outcome.application.api.PendingGrades;
import com.alex.unijourneybackend.modules.student.application.api.CareerTransfers;
import com.alex.unijourneybackend.modules.student.application.port.out.CourseBookingsPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

/**
 * The student confirms, and moves: the career left is closed and loses its bookings, a new one starts with its own register and
 * study plan, and its booklet opens with the recognised exams. One transaction: either all of it happens or nothing.
 */
@Service
public class DegreeChangeMove {

    private final DegreeChangeRepositoryPort requests;
    private final DegreeChangeViews views;
    private final AccountDirectory accounts;
    private final CareerTransfers careers;
    private final CourseBookingsPort bookings;
    private final PendingGrades grades;
    private final ExaminationRepositoryPort booklet;
    private final Clock clock;

    public DegreeChangeMove(
        DegreeChangeRepositoryPort requests,
        DegreeChangeViews views,
        AccountDirectory accounts,
        CareerTransfers careers,
        CourseBookingsPort bookings,
        PendingGrades grades,
        ExaminationRepositoryPort booklet,
        Clock clock
    ) {
        this.requests = requests;
        this.views = views;
        this.accounts = accounts;
        this.careers = careers;
        this.bookings = bookings;
        this.grades = grades;
        this.booklet = booklet;
        this.clock = clock;
    }

    @Transactional
    public DegreeChangeView confirm(String username, UUID id) {
        AccountSummary account = accounts.requireByUsername(username);
        DegreeChangeRequest request = requests.findForUpdate(id)
            .filter(found -> found.getAccount().equals(account.id()))
            .orElseThrow(() -> new NoSuchElementException("Request not found."));
        request.confirm(clock.instant());

        Student left = careers.close(account.id(), request.getRegister());
        // refused or accepted, the student decides first: afterwards nobody could, and the grade would be lost
        if (grades.existFor(left.getRegister()))
            throw new StateConflictException("There is a grade to accept or refuse: do that before you change degree course.");
        bookings.cancelAllOpenBookings(left, username);

        Evaluation evaluation = request.getEvaluation().orElseThrow();
        List<RecognizedCourse> recognized = views.recognized(request, evaluation);
        Student started = start(request, evaluation, left);
        if (!recognized.stream().allMatch(course -> started.hasCourseInStudyPlan(course.course()))) throw planChanged();
        record(recognized, started, account);

        requests.update(request);
        return views.of(request);
    }

    private Student start(DegreeChangeRequest request, Evaluation evaluation, Student left) {
        String curriculum = request.getForm().curriculum();
        Student started;
        try {
            started = careers.start(left.getId(), request.getForm().destination(), curriculum, left.getStudyPlan().getOrdering(), evaluation.entryYear());
        } catch (NoSuchElementException curriculumGone) {
            throw planChanged();
        }
        // the degree course got its curricula after the request: which one is for the student to say
        if (curriculum == null && started.getStudyPlan().getCurriculum().isPresent()) throw planChanged();
        return started;
    }

    private void record(List<RecognizedCourse> recognized, Student started, AccountSummary account) {
        Map<CourseId, Course> courses = views.byId(recognized.stream().map(RecognizedCourse::course));
        for (RecognizedCourse found : recognized) {
            String origin = found.exams().stream().map(PassedExam::name).collect(Collectors.joining(", "));
            booklet.save(Examination.recognized(courses.get(found.course()), started.getRegister(),
                account.firstName(), account.lastName(), found.grade(), found.honors(), found.date(), origin));
        }
    }

    /** What the professor evaluated is no longer what the student would find. */
    private static StateConflictException planChanged() {
        return new StateConflictException("The study plan of the new degree course has changed since the evaluation: withdraw the request and make another.");
    }
}
