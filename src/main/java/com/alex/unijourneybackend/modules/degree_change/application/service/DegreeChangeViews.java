package com.alex.unijourneybackend.modules.degree_change.application.service;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Evaluation;
import com.alex.unijourneybackend.modules.degree_change.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.degree_change.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** Requests with the names and the grades to show, for the student and for the professor. */
@Component
public class DegreeChangeViews {

    private final DegreeCourseRepositoryPort degreeCourses;
    private final CourseRepositoryPort courses;
    private final ExaminationRepositoryPort booklet;

    DegreeChangeViews(DegreeCourseRepositoryPort degreeCourses, CourseRepositoryPort courses, ExaminationRepositoryPort booklet) {
        this.degreeCourses = degreeCourses;
        this.courses = courses;
        this.booklet = booklet;
    }

    DegreeChangeView of(DegreeChangeRequest request) {
        return of(List.of(request)).getFirst();
    }

    List<DegreeChangeView> of(List<DegreeChangeRequest> requests) {
        Map<DegreeCourseId, String> names = new HashMap<>();
        Function<DegreeCourseId, String> name = id -> names.computeIfAbsent(id, wanted ->
            degreeCourses.findById(wanted).map(course -> course.getName()).orElse(""));
        return requests.stream().map(request -> new DegreeChangeView(
            request.getId(),
            request.getStatus(),
            request.getRegister().value(),
            name.apply(request.getOrigin()),
            request.getForm().destination().id(),
            name.apply(request.getForm().destination()),
            request.getForm().curriculum(),
            request.getForm().motivation(),
            request.getForm().notes(),
            request.getCreatedAt(),
            request.getSubmittedAt().orElse(null),
            request.getClosedAt().orElse(null),
            request.getAttachments().stream()
                .map(file -> new DegreeChangeView.File(file.id(), file.fileName(), file.type().mediaType(), file.size(), file.uploadedAt()))
                .toList(),
            request.getEvaluation().map(evaluation -> evaluation(request, evaluation)).orElse(null),
            request.actions())).toList();
    }

    /** The exams of a career that can count elsewhere: not an internship or a final exam, nor one whose course no longer exists. */
    List<PassedExam> passedExams(Register register) {
        List<Examination> entries = booklet.findByRegister(register);
        Map<CourseId, Course> byId = byId(entries.stream().map(entry -> entry.getCourseId()));
        return entries.stream()
            .filter(entry -> entry.getCourseId() != null && byId.containsKey(entry.getCourseId()))
            .filter(entry -> byId.get(entry.getCourseId()).getActivity() == CourseActivity.TAUGHT)
            .map(entry -> {
                Course course = byId.get(entry.getCourseId());
                return new PassedExam(entry.getId().id(), entry.getCourseNameSnapshot(), course.getType(), course.getCfu(),
                    entry.getGrade(), entry.isWithHonors(), entry.getDate());
            })
            .toList();
    }

    Map<CourseId, Course> byId(Stream<CourseId> ids) {
        Collection<CourseId> wanted = ids.filter(Objects::nonNull).collect(Collectors.toSet());
        return wanted.isEmpty() ? Map.of() : courses.findAllByIds(wanted);
    }

    private DegreeChangeView.Evaluation evaluation(DegreeChangeRequest request, Evaluation evaluation) {
        return new DegreeChangeView.Evaluation(evaluation.at(), evaluation.note(), evaluation.entryYear(),
            request.getConfirmBy().orElse(null),
            recognized(request, evaluation).stream()
                .map(found -> new DegreeChangeView.Recognized(found.name(), found.cfu(), found.grade(), found.honors(),
                    found.exams().stream().map(PassedExam::name).toList()))
                .toList());
    }

    /** The courses that count as passed there, with the grades the booklet has now. */
    List<RecognizedCourse> recognized(DegreeChangeRequest request, Evaluation evaluation) {
        if (evaluation.recognitions().isEmpty()) return List.of();
        Map<UUID, PassedExam> exams = passedExams(request.getRegister()).stream()
            .collect(Collectors.toMap(PassedExam::id, Function.identity()));
        Map<CourseId, Course> byId = byId(evaluation.recognitions().stream().map(recognition -> recognition.course()));
        return evaluation.recognitions().stream()
            .filter(recognition -> byId.containsKey(recognition.course()) && exams.keySet().containsAll(recognition.exams()))
            .map(recognition -> {
                Course course = byId.get(recognition.course());
                return new RecognizedCourse(course.getId(), course.getName(), course.getCfu(),
                    recognition.exams().stream().map(exams::get).toList());
            })
            .sorted(Comparator.comparing(RecognizedCourse::name))
            .toList();
    }
}
