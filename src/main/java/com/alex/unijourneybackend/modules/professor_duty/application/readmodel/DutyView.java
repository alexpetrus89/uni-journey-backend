package com.alex.unijourneybackend.modules.professor_duty.application.readmodel;

import java.util.List;

import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;

/** A duty of a degree course and the professors who hold it, for the administrator; possibly nobody. */
public record DutyView(String degreeCourseId, Duty duty, List<Holder> professors) {

    public DutyView {
        professors = List.copyOf(professors);
    }

    public record Holder(String professorCode, String firstName, String lastName) {}
}
