package com.alex.unijourneybackend.modules.course.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.UUID;

import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.course.web.controller.CourseAssignmentController;
import com.alex.unijourneybackend.modules.course.web.model.CourseAssignmentModel.ModuleModel;

@Component
public class CourseAssignmentModelAssembler implements RepresentationModelAssembler<CourseAssignmentView, CourseAssignmentModel> {

    @Override
    public CourseAssignmentModel toModel(CourseAssignmentView view) {
        UUID id = UUID.fromString(view.id());
        CourseAssignmentModel model = new CourseAssignmentModel(view,
            view.modules().stream().map(module -> toModel(id, module)).toList());
        model.add(linkTo(methodOn(CourseAssignmentController.class).assign(id, null)).withRel(Rels.ASSIGN_PROFESSOR));
        if (view.professor() != null)
            model.add(linkTo(methodOn(CourseAssignmentController.class).unassign(id)).withRel(Rels.UNASSIGN_PROFESSOR));
        return model;
    }

    private static ModuleModel toModel(UUID courseId, CourseAssignmentView.Module module) {
        UUID id = UUID.fromString(module.id());
        ModuleModel model = new ModuleModel(module);
        model.add(linkTo(methodOn(CourseAssignmentController.class).assignModule(courseId, id, null)).withRel(Rels.ASSIGN_PROFESSOR));
        if (module.professor() != null)
            model.add(linkTo(methodOn(CourseAssignmentController.class).unassignModule(courseId, id)).withRel(Rels.UNASSIGN_PROFESSOR));
        return model;
    }
}
