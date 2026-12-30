package com.alex.unijourneybackend.modules.prerequisite.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.prerequisite.application.command.add.AddPrerequisiteCommand;
import com.alex.unijourneybackend.modules.prerequisite.application.command.remove.RemovePrerequisiteCommand;
import com.alex.unijourneybackend.modules.prerequisite.application.query.getprerequisites.GetPrerequisitesQuery;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.web.model.CoursePrerequisitesModel;
import com.alex.unijourneybackend.modules.prerequisite.web.model.CoursePrerequisitesModelAssembler;

/**
 * Prerequisites, for administrators with the PREREQUISITES panel (HAL). A prerequisite is a fact, there or not:
 * PUT and DELETE on its address, both safe to repeat. Every change answers with the whole degree course.
 */
@RestController
@RequestMapping("/api/v1/prerequisites")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class PrerequisiteController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final CoursePrerequisitesModelAssembler assembler;

    public PrerequisiteController(CommandBus commandBus, QueryBus queryBus, CoursePrerequisitesModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    /** The courses of a degree course, by year and name, each with its prerequisites and those it could have. */
    @GetMapping
    public ResponseEntity<CollectionModel<CoursePrerequisitesModel>> getByDegreeCourse(@RequestParam String degreeCourse) {
        CollectionModel<CoursePrerequisitesModel> body = toModel(queryBus.dispatch(new GetPrerequisitesQuery(degreeCourse)));
        body.add(linkTo(methodOn(PrerequisiteController.class).getByDegreeCourse(degreeCourse)).withSelfRel());
        return ResponseEntity.ok(body);
    }

    @PutMapping("/{courseId}/{prerequisiteId}")
    public ResponseEntity<CollectionModel<CoursePrerequisitesModel>> add(@PathVariable UUID courseId, @PathVariable UUID prerequisiteId) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(
            new AddPrerequisiteCommand(new CourseId(courseId), new CourseId(prerequisiteId)))));
    }

    @DeleteMapping("/{courseId}/{prerequisiteId}")
    public ResponseEntity<CollectionModel<CoursePrerequisitesModel>> remove(@PathVariable UUID courseId, @PathVariable UUID prerequisiteId) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(
            new RemovePrerequisiteCommand(new CourseId(courseId), new CourseId(prerequisiteId)))));
    }

    private CollectionModel<CoursePrerequisitesModel> toModel(List<CoursePrerequisitesView> courses) {
        return CollectionModel.of(courses.stream().map(assembler::toModel).toList());
    }
}
