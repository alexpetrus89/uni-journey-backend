package com.alex.unijourneybackend.modules.degree_change.domain.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_change.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.degree_change.domain.model.PlanCourse;
import com.alex.unijourneybackend.modules.degree_change.domain.model.Recognition;
import com.alex.unijourneybackend.modules.degree_change.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

/** Which exams of the career to leave can count for which courses of the new plan. The match itself is the professor's decision. */
public final class RecognitionRules {

    /**
     * CFU needed to start from a later year of a bachelor's degree, as the Politecnico di Bari asks for (D.R. 279/2026: 18 for the
     * second, 42 for the third). A suggestion: the professor decides.
     */
    private static final Map<Integer, Integer> BACHELOR_ENTRY = new LinkedHashMap<>();
    static {
        BACHELOR_ENTRY.put(2, 18);
        BACHELOR_ENTRY.put(3, 42);
    }

    private RecognitionRules() {}

    /** Year of course -> recognised CFU that suggest it. Empty where nothing suggests a year. */
    public static Map<Integer, Integer> entryThresholds(DegreeType level) {
        return level == DegreeType.BACHELOR ? Map.copyOf(BACHELOR_ENTRY) : Map.of();
    }

    /** The exams with the name of a course and CFU enough: what the professor would choose anyway. */
    public static List<Recognition> propose(List<PlanCourse> plan, List<PassedExam> exams) {
        List<Recognition> proposals = new ArrayList<>();
        Set<UUID> used = new HashSet<>();
        for (PlanCourse course : plan)
            exams.stream()
                .filter(exam -> !used.contains(exam.id()) && sameName(exam.name(), course.name()) && exam.cfu() >= course.cfu())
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
            require(course != null, "A recognised course is not in the study plan of the request.");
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

    private static boolean sameName(String exam, String course) {
        return normalized(exam).equals(normalized(course));
    }

    /** "geometria ed algebra" is "Geometria e algebra". */
    private static String normalized(String name) {
        return name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT).replace(" ed ", " e ");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new DomainValidationException(message);
    }
}
