package com.alex.unijourneybackend.modules.examination_outcome.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.resolve.ResolveOutcomeCommand;
import com.alex.unijourneybackend.modules.examination_outcome.application.query.getall.GetOutcomesQuery;
import com.alex.unijourneybackend.modules.examination_outcome.application.query.getbyid.GetOutcomeByIdQuery;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeView;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.web.model.OutcomeModel;
import com.alex.unijourneybackend.modules.examination_outcome.web.model.OutcomeModelAssembler;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * Student-facing outcome endpoints (HAL). Outcomes are never deleted: the student closes them
 * through {@code accept} (booklet) or {@code resolve} (refuse / acknowledge), each present only
 * when allowed.
 */
@RestController
@RequestMapping(path = "/api/v1/examination-outcome")
public class ExaminationOutcomeController {

    private final QueryBus queryBus;
    private final CommandBus commandBus;
    private final OutcomeModelAssembler assembler;

    public ExaminationOutcomeController(QueryBus queryBus, CommandBus commandBus, OutcomeModelAssembler assembler) {
        this.queryBus = queryBus;
        this.commandBus = commandBus;
        this.assembler = assembler;
    }

    /** Graded outcomes still waiting for the student's decision. */
    @GetMapping
    public ResponseEntity<CollectionModel<OutcomeModel>> getPendingOutcomes(Principal principal) {
        List<OutcomeView> outcomes = queryBus.dispatch(new GetOutcomesQuery(principal.getName()));
        return ResponseEntity.ok(CollectionModel.of(
            outcomes.stream().map(assembler::toModel).toList(),
            linkTo(methodOn(ExaminationOutcomeController.class).getPendingOutcomes(null)).withSelfRel()));
    }

    @GetMapping(path = "/{id}")
    public ResponseEntity<OutcomeModel> getOutcome(Principal principal, @PathVariable Long id) {
        return ResponseEntity.ok(assembler.toModel(queryBus.dispatch(new GetOutcomeByIdQuery(principal.getName(), id))));
    }

    /** Closes the outcome without registering it in the booklet (refuse a passing grade / acknowledge a fail). */
    @PostMapping(path = "/{id}/resolve")
    public ResponseEntity<OutcomeModel> resolveOutcome(
        Principal principal,
        @PathVariable Long id,
        @Valid @RequestBody(required = false) ResolveOutcomeRequest request
    ) {
        String message = request != null ? request.message() : null;
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new ResolveOutcomeCommand(principal.getName(), id, message))));
    }

    public record ResolveOutcomeRequest(@Size(max = ExaminationOutcome.MESSAGE_MAX_LENGTH) String message) {}
}
