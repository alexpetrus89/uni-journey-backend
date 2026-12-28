package com.alex.unijourneybackend.modules.course.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.UUID;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.application.command.assignprofessor.AssignProfessorCommand;
import com.alex.unijourneybackend.modules.course.application.command.unassignprofessor.UnassignProfessorCommand;
import com.alex.unijourneybackend.modules.course.application.query.getassignableprofessors.GetAssignableProfessorsQuery;
import com.alex.unijourneybackend.modules.course.application.query.getassignments.GetCourseAssignmentsQuery;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.course.web.dto.AssignProfessorRequest;
import com.alex.unijourneybackend.modules.course.web.model.AssignableProfessorModel;
import com.alex.unijourneybackend.modules.course.web.model.CourseAssignmentModel;
import com.alex.unijourneybackend.modules.course.web.model.CourseAssignmentModelAssembler;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

import jakarta.validation.Valid;

/** Who teaches what, for administrators with the PROFESSORS panel (HAL). Every change answers with the updated course. */
@RestController
@RequestMapping("/api/v1/courses")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class CourseAssignmentController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final CourseAssignmentModelAssembler assembler;

    public CourseAssignmentController(CommandBus commandBus, QueryBus queryBus, CourseAssignmentModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    /** The whole curriculum of a degree course, by year and name. */
    @GetMapping
    public ResponseEntity<CollectionModel<CourseAssignmentModel>> getByDegreeCourse(@RequestParam String degreeCourse) {
        return ResponseEntity.ok(CollectionModel.of(
            queryBus.dispatch(new GetCourseAssignmentsQuery(degreeCourse)).stream().map(assembler::toModel).toList(),
            linkTo(methodOn(CourseAssignmentController.class).getByDegreeCourse(degreeCourse)).withSelfRel()));
    }

    @GetMapping("/assignable-professors")
    public ResponseEntity<CollectionModel<AssignableProfessorModel>> getAssignableProfessors() {
        return ResponseEntity.ok(CollectionModel.of(
            queryBus.dispatch(new GetAssignableProfessorsQuery()).stream().map(AssignableProfessorModel::new).toList(),
            linkTo(methodOn(CourseAssignmentController.class).getAssignableProfessors()).withSelfRel()));
    }

    /** The professor of a course; of an integrated course, its coordinator. */
    @PutMapping("/{id}/professor")
    public ResponseEntity<CourseAssignmentModel> assign(@PathVariable UUID id, @Valid @RequestBody AssignProfessorRequest request) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new AssignProfessorCommand(new CourseId(id), null, new ProfessorCode(request.professorCode())))));
    }

    @DeleteMapping("/{id}/professor")
    public ResponseEntity<CourseAssignmentModel> unassign(@PathVariable UUID id) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new UnassignProfessorCommand(new CourseId(id), null))));
    }

    /** The professor who teaches and examines one module of an integrated course. */
    @PutMapping("/{id}/modules/{moduleId}/professor")
    public ResponseEntity<CourseAssignmentModel> assignModule(
        @PathVariable UUID id,
        @PathVariable UUID moduleId,
        @Valid @RequestBody AssignProfessorRequest request
    ) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new AssignProfessorCommand(new CourseId(id), new CourseModuleId(moduleId), new ProfessorCode(request.professorCode())))));
    }

    @DeleteMapping("/{id}/modules/{moduleId}/professor")
    public ResponseEntity<CourseAssignmentModel> unassignModule(@PathVariable UUID id, @PathVariable UUID moduleId) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new UnassignProfessorCommand(new CourseId(id), new CourseModuleId(moduleId)))));
    }
}
