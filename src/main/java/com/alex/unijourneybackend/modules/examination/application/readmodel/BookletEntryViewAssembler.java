package com.alex.unijourneybackend.modules.examination.application.readmodel;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.domain.model.IntegratedExamProgress;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;

/**
 * Builds the booklet: the recorded entries (an integrated course with the grades of its modules)
 * and the integrated courses still in progress (modules passed, others missing).
 */
@Component
public class BookletEntryViewAssembler {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;

    public BookletEntryViewAssembler(CourseRepositoryPort coursePort, DegreeCourseRepositoryPort degreeCoursePort) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
    }

    public BookletEntryView assemble(Examination examination) {
        CourseId courseId = examination.getCourseId();
        return assemble(examination, courseId == null ? null : coursePort.findById(courseId).orElse(null));
    }

    public BookletEntryView assemble(Examination examination, Course course) {
        return assemble(examination, course, List.of());
    }

    /** @param moduleResults the module results recorded in this entry (empty for a plain course) */
    public BookletEntryView assemble(Examination examination, Course course, Collection<ModuleResult> moduleResults) {
        return build(examination, course, moduleResults.stream().filter(r -> r.isRecordedIn(examination)).toList(), new Lookups(List.of()));
    }

    public List<BookletEntryView> assembleAll(Collection<Examination> examinations) {
        return assembleAll(examinations, List.of());
    }

    /** @param moduleResults the student's module results: each recorded one goes under its entry */
    public List<BookletEntryView> assembleAll(Collection<Examination> examinations, Collection<ModuleResult> moduleResults) {
        Lookups lookups = new Lookups(examinations.stream().map(Examination::getCourseId).toList());
        Map<ExaminationId, List<ModuleResult>> byEntry = moduleResults.stream()
            .filter(r -> r.isRecorded())
            .collect(Collectors.groupingBy(r -> r.getExaminationId()));
        return examinations
            .stream()
            .map(x -> build(x, lookups.course(x.getCourseId()), byEntry.getOrDefault(x.getId(), List.of()), lookups))
            .toList();
    }

    /**
     * The integrated courses in progress: for each course with pending module results, the
     * modules that count this year or, if none does, in the latest academic year that has some, and the ones still missing.
     */
    public List<PartialExamView> partials(Collection<ModuleResult> moduleResults, LocalDate today) {
        Map<CourseId, List<ModuleResult>> pendingByCourse = moduleResults.stream()
            .filter(r -> !r.isRecorded())
            .collect(Collectors.groupingBy(r -> r.getCourseId(), LinkedHashMap::new, Collectors.toList()));
        Lookups lookups = new Lookups(pendingByCourse.keySet());

        return pendingByCourse.entrySet().stream()
            .map(entry -> {
                Course course = lookups.course(entry.getKey());
                if (course == null || !course.isIntegrated()) return null;   // course removed or no longer split
                AcademicYear current = AcademicYear.of(today);
                AcademicYear year = entry.getValue().stream().anyMatch(r -> r.isValidIn(current)) ? current
                    : entry.getValue().stream().map(r -> r.getAcademicYear()).max(Comparator.naturalOrder()).orElseThrow();
                return partial(course, IntegratedExamProgress.of(course, entry.getValue()), year, today, lookups);
            })
            .filter(Objects::nonNull)
            .sorted(Comparator.<PartialExamView, LocalDate>comparing(p -> p.validUntil()).thenComparing(p -> p.courseName()))
            .toList();
    }

    /** One integrated course in progress, in the academic year of its latest results. */
    public PartialExamView partial(Course course, IntegratedExamProgress progress, AcademicYear year, LocalDate today) {
        return partial(course, progress, year, today, new Lookups(List.of()));
    }

    private PartialExamView partial(Course course, IntegratedExamProgress progress, AcademicYear year, LocalDate today, Lookups lookups) {
        List<ModuleResult> valid = course.getModules().stream().flatMap(module -> progress.validResult(module.id(), year).stream()).toList();
        List<BookletEntryView.ModuleEntry> passed = valid.stream().map(BookletEntryViewAssembler::moduleEntry).toList();
        // the first to lapse decides: after that day a module has to be taken again
        LocalDate validUntil = valid.stream().map(r -> r.validUntil()).min(Comparator.naturalOrder()).orElse(year.lastDay());
        List<PartialExamView.MissingModule> missing = progress.missingIn(year).stream()
            .map(module -> new PartialExamView.MissingModule(module.name(), module.cfu()))
            .toList();
        return new PartialExamView(
            course.getId().toString(),
            course.getName(),
            course.getCfu(),
            lookups.degreeCourseName(course.getDegreeCourseId()),
            passed,
            missing,
            year.toString(),
            validUntil,
            validUntil.isBefore(today));
    }

    private BookletEntryView build(Examination x, Course course, List<ModuleResult> modules, Lookups lookups) {
        return new BookletEntryView(
            x.getCourseNameSnapshot(),  // nome storico, non quello attuale del corso
            course == null ? null : course.getCfu(),
            x.getGrade(),
            x.isWithHonors(),
            x.getDate(),
            course == null ? null : lookups.degreeCourseName(course.getDegreeCourseId()),
            x.getRecognizedFrom().orElse(null),
            modules.stream().sorted(Comparator.comparing(r -> r.getDate())).map(BookletEntryViewAssembler::moduleEntry).toList()
        );
    }

    private static BookletEntryView.ModuleEntry moduleEntry(ModuleResult r) {
        return new BookletEntryView.ModuleEntry(r.getModuleNameSnapshot(), r.getCfu(), r.getGrade(), r.isWithHonors(), r.getDate());
    }

    /** What the entries of one response refer to: the courses are loaded with one query. */
    private final class Lookups {
        private final Map<CourseId, Course> courses;
        private final Map<DegreeCourseId, String> degreeNames = new HashMap<>();

        /** @param courseIds may hold nulls: a deleted course leaves only its name in the booklet */
        Lookups(Collection<CourseId> courseIds) {
            courses = coursePort.findAllByIds(courseIds.stream().filter(Objects::nonNull).toList());
        }

        Course course(CourseId id) {
            return id == null ? null : courses.get(id);
        }

        String degreeCourseName(DegreeCourseId id) {
            return degreeNames.computeIfAbsent(id, i -> degreeCoursePort
                .findById(Objects.requireNonNull(i, "Id cannot be null"))
                .map(degreeCourse -> Objects.requireNonNull(degreeCourse, "Degree course cannot be null").getName())
                .orElse(null));
        }
    }
}
