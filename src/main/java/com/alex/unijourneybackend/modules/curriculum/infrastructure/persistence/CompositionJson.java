package com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Composition;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;

import tools.jackson.databind.json.JsonMapper;

/** Courses and slots as JSON: the column of the drafts, and what the query of the curricula puts together. */
record CompositionJson(List<PlannedJson> courses, List<SlotJson> slots) {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    record PlannedJson(UUID course, Integer year) {}

    record SlotJson(int year, int semester, int cfu, List<UUID> options) {}

    static Composition read(String json) {
        CompositionJson content = MAPPER.readValue(json, CompositionJson.class);
        return new Composition(
            content.courses().stream().map(planned -> new PlannedCourse(new CourseId(planned.course()), planned.year())).toList(),
            content.slots().stream().map(slot -> new ElectiveSlot(slot.year(), slot.semester(), slot.cfu(),
                slot.options().stream().map(CourseId::new).collect(Collectors.toSet()))).toList());
    }

    static String write(Composition composition) {
        return MAPPER.writeValueAsString(new CompositionJson(
            composition.courses().stream().map(planned -> new PlannedJson(planned.courseId().id(), planned.yearOfStudy())).toList(),
            composition.slots().stream().map(slot -> new SlotJson(slot.yearOfStudy(), slot.semester(), slot.cfu(),
                slot.options().stream().map(CourseId::id).sorted().toList())).toList()));
    }
}
