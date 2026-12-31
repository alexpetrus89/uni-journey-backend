package com.alex.unijourneybackend.modules.credit_recognition.domain.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PlanCourse;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;

/** Which exams of another career can count for which courses of a study plan. The match itself is the professor's decision. */
public final class RecognitionRules {

    private RecognitionRules() {}

    /** Some course of the plan has been passed already, whatever its CFU: there is something to evaluate. */
    public static boolean haveInCommon(List<PlanCourse> plan, List<PassedExam> exams) {
        return plan.stream().anyMatch(course -> exams.stream().anyMatch(exam -> isSame(exam, course)));
    }

    /** The exams of the same course, or with its name, and CFU enough: what the professor would choose anyway. */
    public static List<Recognition> propose(List<PlanCourse> plan, List<PassedExam> exams) {
        List<Recognition> proposals = new ArrayList<>();
        Set<UUID> used = new HashSet<>();
        for (PlanCourse course : plan)
            exams.stream()
                .filter(exam -> !used.contains(exam.id()) && isSame(exam, course) && exam.cfu() >= course.cfu())
                .findFirst()
                .ifPresent(exam -> {
                    used.add(exam.id());
                    proposals.add(new Recognition(course.id(), Set.of(exam.id())));
                });
        return proposals;
    }

    /**
     * @return the courses with the grade each takes
     * @throws DomainValidationException when a match is not possible: the message says which
     */
    public static List<RecognizedCourse> apply(List<PlanCourse> plan, List<PassedExam> exams, List<Recognition> recognitions) {
        Map<CourseId, PlanCourse> courses = plan.stream().collect(Collectors.toMap(PlanCourse::id, Function.identity()));
        Map<UUID, PassedExam> passed = exams.stream().collect(Collectors.toMap(PassedExam::id, Function.identity()));
        Set<CourseId> seen = new HashSet<>();
        Set<UUID> used = new HashSet<>();
        return recognitions.stream().map(recognition -> {
            PlanCourse course = courses.get(recognition.course());
            require(course != null, "A recognised course is not in the study plan.");
            require(seen.add(course.id()), "The course '%s' is recognised twice.".formatted(course.name()));
            List<PassedExam> chosen = recognition.exams().stream().map(id -> {
                PassedExam exam = passed.get(id);
                require(exam != null, "An exam chosen for '%s' cannot be recognised.".formatted(course.name()));
                require(used.add(id), "The exam '%s' is used for two courses.".formatted(exam.name()));
                return exam;
            }).toList();
            RecognizedCourse recognized = new RecognizedCourse(course.id(), course.name(), course.cfu(), chosen);
            require(recognized.examCfu() >= course.cfu(), "'%s' needs exams for at least %d CFU.".formatted(course.name(), course.cfu()));
            return recognized;
        }).toList();
    }

    /** The very course, as an elective taken from another degree course, or one with the same name. */
    private static boolean isSame(PassedExam exam, PlanCourse course) {
        return exam.course().equals(course.id()) || normalized(exam.name()).equals(normalized(course.name()));
    }

    /** "geometria ed algebra" is "Geometria e algebra". */
    private static String normalized(String name) {
        return name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT).replace(" ed ", " e ");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new DomainValidationException(message);
    }
}
