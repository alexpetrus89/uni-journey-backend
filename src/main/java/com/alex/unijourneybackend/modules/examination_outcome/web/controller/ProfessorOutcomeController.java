package com.alex.unijourneybackend.modules.examination_outcome.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.record.RecordOutcomeCommand;
import com.alex.unijourneybackend.modules.examination_outcome.application.query.getappealoutcomes.GetAppealOutcomesQuery;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRow;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.RecordOutcomeRequest;
import com.alex.unijourneybackend.modules.examination_outcome.web.model.AppealOutcomeRowModel;
import com.alex.unijourneybackend.modules.examination_outcome.web.model.OutcomeModelAssembler;

import jakarta.validation.Valid;

/** Professor-facing appeal report (HAL): each row has a {@code record} link while it can be graded. */
@RestController
@RequestMapping(path = "/api/v1/teaching/appeals/{appealId}/outcomes")
public class ProfessorOutcomeController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final OutcomeModelAssembler assembler;

    public ProfessorOutcomeController(CommandBus commandBus, QueryBus queryBus, OutcomeModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    @GetMapping
    public ResponseEntity<CollectionModel<AppealOutcomeRowModel>> getOutcomes(Principal principal, @PathVariable Long appealId) {
        List<AppealOutcomeRow> rows = queryBus.dispatch(new GetAppealOutcomesQuery(principal.getName(), appealId));
        return ResponseEntity.ok(CollectionModel.of(
            rows.stream().map(assembler::toModel).toList(),
            linkTo(methodOn(ProfessorOutcomeController.class).getOutcomes(null, appealId)).withSelfRel()));
    }

    @PutMapping(path = "/{register}")
    public ResponseEntity<AppealOutcomeRowModel> recordOutcome(
        Principal principal,
        @PathVariable Long appealId,
        @PathVariable String register,
        @Valid @RequestBody RecordOutcomeRequest request
    ) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new RecordOutcomeCommand(
            principal.getName(), appealId, register, request.present(), request.grade(), request.withHonors()))));
    }
}
