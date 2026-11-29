package com.alex.unijourneybackend.modules.examination_outcome.web.controller;

import java.security.Principal;
import java.util.List;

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
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.AppealOutcomeResponse;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.RecordOutcomeRequest;

import jakarta.validation.Valid;

/**
 * Professor-facing REST endpoints for the results of an appeal.
 * Authorized via {@code professorUrls} in paths-by-role-mappings.json.
 */
@RestController
@RequestMapping(path = "/api/v1/teaching/appeals/{appealId}/outcomes")
public class ProfessorOutcomeController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public ProfessorOutcomeController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }


    /** Booked students of the appeal with their (possibly missing) outcome. */
    @GetMapping
    public ResponseEntity<List<AppealOutcomeResponse>> getOutcomes(Principal principal, @PathVariable Long appealId) {
        return ResponseEntity.ok(queryBus.dispatch(new GetAppealOutcomesQuery(principal.getName(), appealId)));
    }


    /** Records or corrects the result of a booked student. */
    @PutMapping(path = "/{register}")
    public ResponseEntity<AppealOutcomeResponse> recordOutcome(
        Principal principal,
        @PathVariable Long appealId,
        @PathVariable String register,
        @Valid @RequestBody RecordOutcomeRequest request
    ) {
        return ResponseEntity.ok(commandBus.dispatch(new RecordOutcomeCommand(
            principal.getName(), appealId, register, request.present(), request.grade(), request.withHonors())));
    }


}
