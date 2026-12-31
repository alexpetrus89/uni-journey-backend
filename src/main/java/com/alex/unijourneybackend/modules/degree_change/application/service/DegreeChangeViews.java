package com.alex.unijourneybackend.modules.degree_change.application.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Evaluation;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.ExamRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

/** Requests with the names and the grades to show, for the student and for the professor. */
@Component
public class DegreeChangeViews {

    private final DegreeCourseRepositoryPort degreeCourses;
    private final ExamRecognition recognition;

    DegreeChangeViews(DegreeCourseRepositoryPort degreeCourses, ExamRecognition recognition) {
        this.degreeCourses = degreeCourses;
        this.recognition = recognition;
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
        return recognition.recognized(recognition.passedExams(request.getRegister()), evaluation.recognitions());
    }
}
