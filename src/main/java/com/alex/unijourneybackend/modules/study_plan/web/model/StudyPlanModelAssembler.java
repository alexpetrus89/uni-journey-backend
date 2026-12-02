package com.alex.unijourneybackend.modules.study_plan.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanAction;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.study_plan.web.controller.StudyPlanController;

@Component
public class StudyPlanModelAssembler {

    public StudyPlanModel toModel(StudyPlanView view) {
        StudyPlanModel model = new StudyPlanModel(view.ordering(), view.courses().stream().map(this::toPlanCourse).toList());
        model.add(linkTo(methodOn(StudyPlanController.class).getStudyPlan(null)).withSelfRel());
        return model;
    }

    /** A plan course: {@code replace} leads to the candidates of its own degree course. */
    private StudyPlanCourseModel toPlanCourse(StudyPlanCourseView view) {
        StudyPlanCourseModel model = new StudyPlanCourseModel(view);
        if (view.allows(StudyPlanAction.REPLACE))
            model.add(linkTo(methodOn(StudyPlanController.class)
                .getAvailableCourses(view.degreeCourse(), view.name(), view.degreeCourse(), null))
                .withRel(Rels.REPLACE));
        return model;
    }

    /** A candidate: {@code swap} only when it can take the place of the replaced course. */
    public StudyPlanCourseModel toCandidate(StudyPlanCourseView view) {
        StudyPlanCourseModel model = new StudyPlanCourseModel(view);
        if (view.allows(StudyPlanAction.SWAP_IN))
            model.add(linkTo(methodOn(StudyPlanController.class).swapCourse(null, null)).withRel(Rels.SWAP));
        return model;
    }
}
