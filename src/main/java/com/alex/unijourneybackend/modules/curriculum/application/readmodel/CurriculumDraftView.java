package com.alex.unijourneybackend.modules.curriculum.application.readmodel;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.modules.curriculum.domain.model.CurriculumDraft;
import com.alex.unijourneybackend.modules.curriculum.domain.model.RuleCheck;

/**
 * A draft and how it stands with every rule.
 *
 * @param revision    it changes a published curriculum: the name cannot change any more
 * @param publishable every blocking rule is respected
 */
public record CurriculumDraftView(
    String id,
    String degreeCourse,
    String name,
    String description,
    boolean revision,
    long version,
    Instant updatedAt,
    List<Course> courses,
    List<Slot> slots,
    List<Check> checks,
    boolean publishable
) {

    public CurriculumDraftView {
        courses = List.copyOf(courses);
        slots = List.copyOf(slots);
        checks = List.copyOf(checks);
    }

    /** @param yearOfStudy the year in this curriculum, null when it is the year of the course */
    public record Course(String id, Integer yearOfStudy) {}

    /** @param options ids of the courses to choose from; none: a free choice */
    public record Slot(int yearOfStudy, int semester, int cfu, List<String> options) {
        public Slot {
            options = List.copyOf(options);
        }
    }

    /** The fields are those of {@link RuleCheck}. */
    public record Check(RuleCheck.Rule rule, boolean blocking, boolean satisfied, Integer year, Integer value, Integer min, Integer max,
        List<String> courses) {
        public Check {
            courses = List.copyOf(courses);
        }
    }

    public static CurriculumDraftView of(CurriculumDraft draft, String degreeCourse, boolean revision, List<RuleCheck> checks) {
        return new CurriculumDraftView(
            draft.id().toString(), degreeCourse, draft.name(), draft.description(), revision, draft.version(), draft.updatedAt(),
            draft.composition().courses().stream().map(planned -> new Course(planned.courseId().toString(), planned.yearOfStudy())).toList(),
            draft.composition().slots().stream().map(slot -> new Slot(slot.yearOfStudy(), slot.semester(), slot.cfu(),
                slot.options().stream().map(id -> id.toString()).sorted().toList())).toList(),
            checks.stream().map(check -> new Check(check.rule(), check.rule().isBlocking(), check.satisfied(), check.year(), check.value(),
                check.min(), check.max(), check.courses())).toList(),
            checks.stream().noneMatch(RuleCheck::blocks));
    }
}
