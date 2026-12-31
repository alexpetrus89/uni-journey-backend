package com.alex.unijourneybackend.modules.credit_recognition.domain.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PlanCourse;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;

/**
 * Which exams of another career can count for which courses of a study plan. The match itself is the professor's decision.
 *
 * <p>No CFU counts twice, and as few as possible are lost: an integrated exam is offered module by module, and an exam of many CFU can
 * count for several courses, as long as it has CFU for all of them. Such an exam is the only one of each of those courses: so what is left
 * of it is a subtraction, for the professor too.
 */
public final class RecognitionRules {

    /** "fisica generale 2", "fisica generale II". */
    private static final Pattern NUMBERED = Pattern.compile("(.+) (\\d|i{1,3})");

    private RecognitionRules() {}

    /** Some course of the plan has been passed already, or a part of it, whatever its CFU: there is something to evaluate. */
    public static boolean haveInCommon(List<PlanCourse> plan, List<PassedExam> exams) {
        return plan.stream().anyMatch(course -> exams.stream().anyMatch(exam -> isSame(exam, course)));
    }

    /**
     * What the professor would choose anyway, where the CFU are enough: the exam of the same course or with its name, "analisi matematica" and
     * its modules for "analisi matematica 1" and "2", and these two for that one.
     */
    public static List<Recognition> propose(List<PlanCourse> plan, List<PassedExam> exams) {
        List<PassedExam> ordered = exams.stream().sorted(PassedExam.byName()).toList();
        Map<UUID, Integer> left = ordered.stream().collect(Collectors.toMap(PassedExam::id, PassedExam::cfu));
        List<Recognition> proposals = new ArrayList<>();
        for (PlanCourse course : plan) {
            List<PassedExam> same = ordered.stream().filter(exam -> isSame(exam, course)).toList();
            Optional<PassedExam> enough = same.stream().filter(exam -> left.get(exam.id()) >= course.cfu()).findFirst();
            if (enough.isPresent()) {
                left.merge(enough.get().id(), -course.cfu(), Integer::sum);
                proposals.add(new Recognition(course.id(), Set.of(enough.get().id())));
                continue;
            }
            List<PassedExam> together = together(course, same.stream().filter(exam -> left.get(exam.id()) == exam.cfu()).toList());
            if (together.isEmpty()) continue;
            together.forEach(exam -> left.put(exam.id(), 0));
            proposals.add(new Recognition(course.id(), together.stream().map(PassedExam::id).collect(Collectors.toSet())));
        }
        return proposals;
    }

    /** The first ones that reach the CFU of the course, none if they are not enough. */
    private static List<PassedExam> together(PlanCourse course, List<PassedExam> exams) {
        List<PassedExam> chosen = new ArrayList<>();
        int cfu = 0;
        for (PassedExam exam : exams) {
            chosen.add(exam);
            cfu += exam.cfu();
            if (cfu >= course.cfu()) return chosen;
        }
        return List.of();
    }

    /**
     * @return the courses with the grade each takes
     * @throws DomainValidationException when a match is not possible: the message says which
     */
    public static List<RecognizedCourse> apply(List<PlanCourse> plan, List<PassedExam> exams, List<Recognition> recognitions) {
        Map<CourseId, PlanCourse> courses = plan.stream().collect(Collectors.toMap(PlanCourse::id, Function.identity()));
        Map<UUID, PassedExam> passed = exams.stream().collect(Collectors.toMap(PassedExam::id, Function.identity()));
        Set<CourseId> seen = new HashSet<>();
        List<RecognizedCourse> recognized = recognitions.stream().map(recognition -> {
            PlanCourse course = courses.get(recognition.course());
            require(course != null, "A recognised course is not in the study plan.");
            require(seen.add(course.id()), "The course '%s' is recognised twice.".formatted(course.name()));
            List<PassedExam> chosen = recognition.exams().stream().map(id -> {
                PassedExam exam = passed.get(id);
                require(exam != null, "An exam chosen for '%s' cannot be recognised.".formatted(course.name()));
                return exam;
            }).toList();
            RecognizedCourse found = new RecognizedCourse(course.id(), course.name(), course.cfu(), chosen);
            require(found.examCfu() >= course.cfu(), "'%s' needs exams for at least %d CFU.".formatted(course.name(), course.cfu()));
            return found;
        }).toList();
        exams.forEach(exam -> requireCfuFor(exam, recognized.stream().filter(course -> course.exams().contains(exam)).toList()));
        return recognized;
    }

    private static void requireCfuFor(PassedExam exam, List<RecognizedCourse> courses) {
        if (courses.size() < 2) return;
        require(courses.stream().allMatch(course -> course.exams().size() == 1),
            "The exam '%s' counts for several courses: it must be the only one for each of them.".formatted(exam.label()));
        int needed = courses.stream().mapToInt(RecognizedCourse::cfu).sum();
        require(needed <= exam.cfu(), "The exam '%s' has %d CFU, too few for courses of %d.".formatted(exam.label(), exam.cfu(), needed));
    }

    /**
     * The very course, as an elective taken from another degree course, one with the same name, or a part of it: "fisica 1" for "fisica" and the
     * other way round, the second module of "fisica" for "fisica 2", the module "marketing" for "marketing".
     */
    private static boolean isSame(PassedExam exam, PlanCourse course) {
        Name wanted = Name.of(course.name());
        Name taken = Name.of(exam.name());
        if (exam.course().equals(course.id()) || taken.equals(wanted)) return true;
        if (exam.module() == null) return taken.title().equals(wanted.title()) && (taken.number() == 0 || wanted.number() == 0);
        return Name.of(exam.module().name()).equals(wanted) || (taken.number() == 0 && new Name(taken.title(), exam.module().position()).equals(wanted));
    }

    /** @param number 0 without one */
    private record Name(String title, int number) {

        /** "geometria ed algebra" is "Geometria e algebra". */
        static Name of(String name) {
            String normalized = name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT).replace(" ed ", " e ");
            Matcher numbered = NUMBERED.matcher(normalized);
            if (!numbered.matches()) return new Name(normalized, 0);
            String number = numbered.group(2);
            return new Name(numbered.group(1), number.startsWith("i") ? number.length() : Integer.parseInt(number));
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new DomainValidationException(message);
    }
}
