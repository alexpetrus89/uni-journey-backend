package com.alex.unijourneybackend.modules.credit_recognition.application.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.credit_recognition.application.api.CreditRecognitionHistory;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.ExamRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.application.port.out.CreditRecognitionRepositoryPort;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditRecognitionView;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditEvaluation;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The student's side: the files of the signed-in account, only to read. */
@Service
@Transactional(readOnly = true)
public class CreditRecognitionService implements CreditRecognitionHistory {

    private final CreditRecognitionRepositoryPort files;
    private final AccountDirectory accounts;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final ProfessorDuties duties;
    private final EarnedCredits credits;
    private final ExamRecognition recognition;

    CreditRecognitionService(
        CreditRecognitionRepositoryPort files, AccountDirectory accounts, DegreeCourseRepositoryPort degreeCourses, ProfessorDuties duties,
        EarnedCredits credits, ExamRecognition recognition
    ) {
        this.files = files;
        this.accounts = accounts;
        this.degreeCourses = degreeCourses;
        this.duties = duties;
        this.credits = credits;
        this.recognition = recognition;
    }

    public List<CreditRecognitionView> mine(String username) {
        return files.findByAccount(accounts.requireByUsername(username).id()).stream().map(this::view).toList();
    }

    @Override
    public List<Entry> ofAccount(UserId account) {
        return files.findByAccount(account).stream()
            .map(this::view)
            .map(view -> new Entry(view.register(), view.degreeCourse(), view.status().name(), view.openedAt(),
                view.evaluation() == null ? null : view.evaluation().note(),
                view.evaluation() == null ? List.of() : view.evaluation().recognized().stream().map(found -> found.course()).toList()))
            .toList();
    }

    CreditRecognitionView view(CreditRecognition file) {
        return new CreditRecognitionView(
            file.getId(),
            file.getStatus(),
            file.getRegister().value(),
            degreeCourses.findById(file.getDegreeCourse()).map(course -> course.getName()).orElse(""),
            file.getOpenedAt(),
            // nobody evaluates their own credits
            duties.professorsOf(Duty.CREDIT_RECOGNITIONS, file.getDegreeCourse()).stream().anyMatch(professor -> !professor.equals(file.getAccount())),
            file.getEvaluation().map(evaluation -> evaluation(file, evaluation)).orElse(null));
    }

    private CreditRecognitionView.Evaluation evaluation(CreditRecognition file, CreditEvaluation evaluation) {
        List<RecognizedCourse> recognized = evaluation.recognitions().isEmpty()
            ? List.of()
            : recognition.recognized(credits.examsBefore(file.getAccount(), file.getRegister()), evaluation.recognitions());
        return new CreditRecognitionView.Evaluation(evaluation.at(), evaluation.note(), recognized.stream()
            .map(found -> new CreditRecognitionView.Recognized(found.name(), found.cfu(), found.grade(), found.honors(),
                found.exams().stream().map(PassedExam::name).toList()))
            .toList());
    }
}
