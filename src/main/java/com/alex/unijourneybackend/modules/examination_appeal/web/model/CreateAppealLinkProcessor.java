package com.alex.unijourneybackend.modules.examination_appeal.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.course.web.model.TeachingCourseModel;
import com.alex.unijourneybackend.modules.examination_appeal.web.controller.ProfessorAppealController;

/**
 * Adds {@code create-appeal} to the courses a professor teaches. The course module doesn't know
 * about appeals: this module, which already depends on courses, contributes the link.
 */
@Component
public class CreateAppealLinkProcessor implements RepresentationModelProcessor<TeachingCourseModel> {

    @Override
    public TeachingCourseModel process(TeachingCourseModel model) {
        return model.add(linkTo(methodOn(ProfessorAppealController.class).createAppeal(null, null)).withRel(Rels.CREATE_APPEAL));
    }
}
