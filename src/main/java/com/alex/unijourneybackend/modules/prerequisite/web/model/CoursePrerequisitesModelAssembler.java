package com.alex.unijourneybackend.modules.prerequisite.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.web.controller.PrerequisiteController;
import com.alex.unijourneybackend.modules.prerequisite.web.model.CoursePrerequisitesModel.ItemModel;

@Component
public class CoursePrerequisitesModelAssembler implements RepresentationModelAssembler<CoursePrerequisitesView, CoursePrerequisitesModel> {

    @Override
    public CoursePrerequisitesModel toModel(CoursePrerequisitesView view) {
        UUID course = UUID.fromString(view.id());
        List<ItemModel> prerequisites = view.prerequisites().stream()
            .map(item -> new ItemModel(item).add(linkTo(methodOn(PrerequisiteController.class)
                .remove(course, UUID.fromString(item.id()))).withRel(Rels.REMOVE_PREREQUISITE)))
            .toList();
        List<ItemModel> candidates = view.candidates().stream()
            .map(item -> new ItemModel(item).add(linkTo(methodOn(PrerequisiteController.class)
                .add(course, UUID.fromString(item.id()))).withRel(Rels.ADD_PREREQUISITE)))
            .toList();
        return new CoursePrerequisitesModel(view, prerequisites, candidates);
    }
}
