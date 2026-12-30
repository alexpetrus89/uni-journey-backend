package com.alex.unijourneybackend.modules.professor_duty.web.controller;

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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor_duty.application.command.entrust.EntrustDutyCommand;
import com.alex.unijourneybackend.modules.professor_duty.application.command.withdraw.WithdrawDutyCommand;
import com.alex.unijourneybackend.modules.professor_duty.application.query.getduties.GetDutiesQuery;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.professor_duty.web.dto.EntrustDutyRequest;
import com.alex.unijourneybackend.modules.professor_duty.web.model.DutyModel;
import com.alex.unijourneybackend.modules.professor_duty.web.model.DutyModelAssembler;

import jakarta.validation.Valid;

/**
 * The duties of the professors, for administrators with the PROFESSORS panel (HAL). Both changes are safe to repeat
 * and answer with all the duties of the degree course.
 */
@RestController
@RequestMapping("/api/v1/professor-duties")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class ProfessorDutyController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final DutyModelAssembler assembler;

    public ProfessorDutyController(CommandBus commandBus, QueryBus queryBus, DutyModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    /** Every duty of a degree course, also those nobody holds. */
    @GetMapping
    public ResponseEntity<CollectionModel<DutyModel>> getByDegreeCourse(@RequestParam String degreeCourse) {
        CollectionModel<DutyModel> body = toModel(queryBus.dispatch(new GetDutiesQuery(degreeCourse)));
        body.add(linkTo(methodOn(ProfessorDutyController.class).getByDegreeCourse(degreeCourse)).withSelfRel());
        return ResponseEntity.ok(body);
    }

    @PostMapping("/{degreeCourseId}/{duty}/professors")
    public ResponseEntity<CollectionModel<DutyModel>> entrust(
        @PathVariable UUID degreeCourseId,
        @PathVariable Duty duty,
        @Valid @RequestBody EntrustDutyRequest request
    ) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(
            new EntrustDutyCommand(new DegreeCourseId(degreeCourseId), duty, new ProfessorCode(request.professorCode())))));
    }

    @DeleteMapping("/{degreeCourseId}/{duty}/professors/{professorCode}")
    public ResponseEntity<CollectionModel<DutyModel>> withdraw(
        @PathVariable UUID degreeCourseId,
        @PathVariable Duty duty,
        @PathVariable String professorCode
    ) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(
            new WithdrawDutyCommand(new DegreeCourseId(degreeCourseId), duty, new ProfessorCode(professorCode)))));
    }

    private CollectionModel<DutyModel> toModel(List<DutyView> duties) {
        return CollectionModel.of(duties.stream().map(assembler::toModel).toList());
    }
}
