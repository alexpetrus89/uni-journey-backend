package com.alex.unijourneybackend.modules.curriculum.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumDraftRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.domain.exception.CurriculumNameTakenException;
import com.alex.unijourneybackend.modules.curriculum.domain.exception.CurriculumNotReadyException;
import com.alex.unijourneybackend.modules.curriculum.domain.exception.LastCurriculumException;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Composition;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumDraft;
import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.PublishedCurriculum;
import com.alex.unijourneybackend.modules.curriculum.domain.model.RuleCheck;
import com.alex.unijourneybackend.modules.curriculum.domain.service.CurriculumRules;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.prerequisite.application.api.CoursePrerequisites;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.regulation.application.api.RegulationDirectory;

/**
 * Where a professor writes the curricula of a degree course. Every method asks first whether they hold the duty. What
 * decides on the curricula as a whole (a new name, a publication, a withdrawal) holds a lock on the degree course.
 * <p>
 * A student's plan is a copy: nothing here touches who is already enrolled.
 */
@Service
@Transactional(readOnly = true)
public class CurriculumDesk {

    private final CurriculumRepositoryPort curricula;
    private final CurriculumDraftRepositoryPort drafts;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final CourseRepositoryPort courses;
    private final CoursePrerequisites prerequisites;
    private final ProfessorDuties duties;
    private final RegulationDirectory regulations;
    private final Clock clock;

    public CurriculumDesk(
        CurriculumRepositoryPort curricula,
        CurriculumDraftRepositoryPort drafts,
        DegreeCourseRepositoryPort degreeCourses,
        CourseRepositoryPort courses,
        CoursePrerequisites prerequisites,
        ProfessorDuties duties,
        RegulationDirectory regulations,
        Clock clock
    ) {
        this.curricula = curricula;
        this.drafts = drafts;
        this.degreeCourses = degreeCourses;
        this.courses = courses;
        this.prerequisites = prerequisites;
        this.duties = duties;
        this.regulations = regulations;
        this.clock = clock;
    }

    public CurriculumDeskView ofDegreeCourse(String username, String degreeCourseName) {
        DegreeCourse degreeCourse = entrusted(username, degreeCourseName);
        List<PublishedCurriculum> published = curricula.findByDegreeCourse(degreeCourse.getId());
        List<CurriculumDraft> open = drafts.findByDegreeCourse(degreeCourse.getId());
        Map<CourseId, Course> catalogue = coursesOf(degreeCourse);
        Set<CurriculumId> publishedIds = published.stream().map(PublishedCurriculum::id).collect(Collectors.toSet());
        Set<CurriculumId> draftIds = open.stream().map(CurriculumDraft::id).collect(Collectors.toSet());
        boolean moreThanOne = offered(published) > 1;
        return new CurriculumDeskView(
            degreeCourse.getName(), degreeCourse.getGraduationClass(), degreeCourse.getDuration(),
            catalogue.values().stream()
                .map(course -> new CurriculumDeskView.Course(course.getId().toString(), course.getName(), course.getCfu(),
                    course.getYearOfStudy(), course.lastSemester(), course.getActivity()))
                .sorted(Comparator.comparingInt(CurriculumDeskView.Course::yearOfStudy).thenComparing(CurriculumDeskView.Course::name))
                .toList(),
            published.stream()
                .map(one -> new CurriculumDeskView.Published(one.id().toString(), one.curriculum().name(), one.curriculum().description(),
                    cfu(one.curriculum(), catalogue), one.isOffered(), one.isOffered() && moreThanOne, draftIds.contains(one.id())))
                .toList(),
            open.stream()
                .map(draft -> new CurriculumDeskView.DraftSummary(draft.id().toString(), draft.name(), draft.updatedAt(), publishedIds.contains(draft.id())))
                .toList());
    }

    public CurriculumDraftView draft(String username, CurriculumId id) {
        CurriculumDraft draft = requireDraft(id);
        return view(draft, entrusted(username, draft.degreeCourseId()));
    }

    /** @param copyOf a curriculum of the same degree course to start from, null to start from nothing */
    @Transactional
    public CurriculumDraftView create(String username, String degreeCourseName, String name, String description, CurriculumId copyOf) {
        DegreeCourse degreeCourse = entrusted(username, degreeCourseName);
        curricula.lock(degreeCourse.getId());
        Composition start = copyOf == null ? Composition.EMPTY : Composition.of(requirePublished(degreeCourse.getId(), copyOf).curriculum());
        CurriculumDraft draft = newDraft(CurriculumId.newId(), degreeCourse.getId(), name, description, start);
        requireNameFree(draft);
        drafts.add(draft);
        return view(draft, degreeCourse);
    }

    /** The draft that changes a published curriculum: the one already open, also by a colleague, or a new one. */
    @Transactional
    public CurriculumDraftView revise(String username, CurriculumId id) {
        DegreeCourse degreeCourse = entrustedWith(username, id);
        curricula.lock(degreeCourse.getId());
        CurriculumDraft draft = drafts.findById(id).orElseGet(() -> {
            Curriculum current = requirePublished(degreeCourse.getId(), id).curriculum();
            CurriculumDraft created = newDraft(id, degreeCourse.getId(), current.name(), current.description(), Composition.of(current));
            drafts.add(created);
            return created;
        });
        return view(draft, degreeCourse);
    }

    /**
     * Saves the draft as it is, complete or not.
     *
     * @param version    the one the changes were made on
     * @param courseIds  courses of the degree course, each in its own year: only one that an existing curriculum already
     *     teaches in another year, and that the draft already had, keeps that year
     */
    @Transactional
    public CurriculumDraftView save(
        String username, CurriculumId id, long version, String name, String description, Collection<CourseId> courseIds, List<ElectiveSlot> slots
    ) {
        CurriculumDraft current = requireDraft(id);
        DegreeCourse degreeCourse = entrusted(username, current.degreeCourseId());
        Composition composition = new Composition(planned(courseIds, current), slots);
        Set<CourseId> known = coursesOf(degreeCourse).keySet();
        Guard.isTrue(known.containsAll(composition.allCourseIds()), "A curriculum holds only courses of its degree course");
        Guard.isTrue(slots.stream().allMatch(slot -> slot.yearOfStudy() <= degreeCourse.getDuration()),
            "The year of a slot must be one of the degree course");

        CurriculumDraft changed = new CurriculumDraft(id, current.degreeCourseId(), name, description, composition, version, now());
        if (!changed.name().equals(current.name())) {
            curricula.lock(degreeCourse.getId());
            Guard.isTrue(curricula.findDegreeCourseOf(id).isEmpty(), "The name of a published curriculum cannot change");
            requireNameFree(changed);
        }
        long saved = drafts.update(changed);
        return view(new CurriculumDraft(id, changed.degreeCourseId(), changed.name(), changed.description(), composition, saved, changed.updatedAt()),
            degreeCourse);
    }

    /** Throws the draft away; what is published stays as it is. */
    @Transactional
    public void discard(String username, CurriculumId id) {
        CurriculumDraft draft = requireDraft(id);
        entrusted(username, draft.degreeCourseId());
        drafts.delete(draft);
    }

    /** @param version the one the professor saw: rules checked on it, not on what a colleague saved meanwhile */
    @Transactional
    public CurriculumDeskView publish(String username, CurriculumId id, long version) {
        DegreeCourse degreeCourse = entrusted(username, requireDraft(id).degreeCourseId());
        curricula.lock(degreeCourse.getId());
        CurriculumDraft draft = requireDraft(id);
        if (draft.version() != version) throw new ConcurrentUpdateException(null);
        List<RuleCheck> checks = check(draft, degreeCourse);
        if (checks.stream().anyMatch(RuleCheck::blocks))
            throw new CurriculumNotReadyException("The curriculum breaks these rules: "
                + checks.stream().filter(RuleCheck::blocks).map(check -> check.rule().name()).distinct().collect(Collectors.joining(", ")));
        curricula.publish(id, draft.toCurriculum());
        drafts.delete(draft);
        return ofDegreeCourse(username, degreeCourse.getName());
    }

    /** No longer offered to who enrolls. Safe to repeat. */
    @Transactional
    public CurriculumDeskView withdraw(String username, CurriculumId id) {
        DegreeCourse degreeCourse = entrustedWith(username, id);
        curricula.lock(degreeCourse.getId());
        List<PublishedCurriculum> all = curricula.findByDegreeCourse(degreeCourse.getId());
        if (all.stream().anyMatch(one -> one.id().equals(id) && one.isOffered())) {
            if (offered(all) == 1) throw new LastCurriculumException("A degree course with curricula must offer at least one.");
            curricula.changeWithdrawal(id, now());
        }
        return ofDegreeCourse(username, degreeCourse.getName());
    }

    @Transactional
    public CurriculumDeskView offerAgain(String username, CurriculumId id) {
        DegreeCourse degreeCourse = entrustedWith(username, id);
        curricula.lock(degreeCourse.getId());
        curricula.changeWithdrawal(id, null);
        return ofDegreeCourse(username, degreeCourse.getName());
    }

    // ----- who may
    private DegreeCourse entrusted(String username, String degreeCourseName) {
        return entrusted(username, degreeCourses.findByName(degreeCourseName)
            .orElseThrow(() -> new NoSuchElementException("Degree course '%s' not found.".formatted(degreeCourseName))));
    }

    private DegreeCourse entrusted(String username, DegreeCourseId id) {
        return entrusted(username, degreeCourses.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Degree course '%s' not found.".formatted(id))));
    }

    private DegreeCourse entrustedWith(String username, CurriculumId curriculum) {
        return entrusted(username, curricula.findDegreeCourseOf(curriculum).orElseThrow(() -> notFound(curriculum)));
    }

    private DegreeCourse entrusted(String username, DegreeCourse degreeCourse) {
        duties.require(username, Duty.CURRICULA, degreeCourse.getId());
        return degreeCourse;
    }

    // ----- look-ups
    private CurriculumDraft requireDraft(CurriculumId id) {
        return drafts.findById(id).orElseThrow(() -> new NoSuchElementException("Draft '%s' not found.".formatted(id)));
    }

    private PublishedCurriculum requirePublished(DegreeCourseId degreeCourse, CurriculumId id) {
        return curricula.findByDegreeCourse(degreeCourse).stream().filter(one -> one.id().equals(id)).findFirst().orElseThrow(() -> notFound(id));
    }

    private static NoSuchElementException notFound(CurriculumId id) {
        return new NoSuchElementException("Curriculum '%s' not found.".formatted(id));
    }

    private Map<CourseId, Course> coursesOf(DegreeCourse degreeCourse) {
        return courses.findByDegreeCourseId(PageQuery.unpaged(), degreeCourse.getId()).content().stream()
            .collect(Collectors.toMap(Course::getId, Function.identity()));
    }

    private void requireNameFree(CurriculumDraft draft) {
        boolean taken = curricula.findByDegreeCourse(draft.degreeCourseId()).stream()
                .anyMatch(one -> !one.id().equals(draft.id()) && one.curriculum().name().equalsIgnoreCase(draft.name()))
            || drafts.findByDegreeCourse(draft.degreeCourseId()).stream()
                .anyMatch(one -> !one.id().equals(draft.id()) && one.name().equalsIgnoreCase(draft.name()));
        if (taken) throw new CurriculumNameTakenException("The degree course already has a curriculum or a draft called '%s'.".formatted(draft.name()));
    }

    // ----- what
    private CurriculumDraft newDraft(CurriculumId id, DegreeCourseId degreeCourse, String name, String description, Composition composition) {
        return new CurriculumDraft(id, degreeCourse, name, description, composition, 0, now());
    }

    private List<PlannedCourse> planned(Collection<CourseId> ids, CurriculumDraft current) {
        Map<CourseId, Integer> years = new HashMap<>();
        curricula.findByDegreeCourse(current.degreeCourseId()).stream().filter(one -> one.id().equals(current.id()))
            .forEach(one -> one.curriculum().courses().forEach(planned -> years.put(planned.courseId(), planned.yearOfStudy())));
        current.composition().courses().forEach(planned -> years.put(planned.courseId(), planned.yearOfStudy()));
        List<PlannedCourse> planned = new ArrayList<>();
        ids.forEach(id -> planned.add(new PlannedCourse(id, years.get(id))));
        return planned;
    }

    private List<RuleCheck> check(CurriculumDraft draft, DegreeCourse degreeCourse) {
        return new CurriculumRules(degreeCourse, coursesOf(degreeCourse), prerequisites.of(draft.composition().allCourseIds()),
            regulations.inForceOn(LocalDate.now(clock))).check(draft.composition());
    }

    private CurriculumDraftView view(CurriculumDraft draft, DegreeCourse degreeCourse) {
        return CurriculumDraftView.of(draft, degreeCourse.getName(), curricula.findDegreeCourseOf(draft.id()).isPresent(), check(draft, degreeCourse));
    }

    private static long offered(List<PublishedCurriculum> curricula) {
        return curricula.stream().filter(PublishedCurriculum::isOffered).count();
    }

    private static int cfu(Curriculum curriculum, Map<CourseId, Course> catalogue) {
        return curriculum.courses().stream().mapToInt(planned -> catalogue.get(planned.courseId()).getCfu()).sum()
            + curriculum.slots().stream().mapToInt(ElectiveSlot::cfu).sum();
    }

    /** As precise as the column. */
    private Instant now() { return clock.instant().truncatedTo(ChronoUnit.MICROS); }
}
