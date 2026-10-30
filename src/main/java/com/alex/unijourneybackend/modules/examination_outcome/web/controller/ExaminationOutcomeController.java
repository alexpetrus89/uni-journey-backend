package com.alex.unijourneybackend.modules.examination_outcome.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.delete.DeleteOutcomeCommand;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.resolve.ResolveOutcomeCommand;
import com.alex.unijourneybackend.modules.examination_outcome.application.query.getall.GetOutcomesQuery;
import com.alex.unijourneybackend.modules.examination_outcome.application.query.getbyid.GetOutcomeByIdQuery;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.ExaminationOutcomeDto;

import jakarta.validation.constraints.Size;

/**
 * Student-facing REST endpoints for examination outcomes.
 * Professor/admin endpoints (creating/grading an outcome) are intentionally
 * out of scope here.
 */
@RestController
@RequestMapping(path = "/api/v1/examination-outcome")
public class ExaminationOutcomeController {

    private final QueryBus queryBus;
    private final CommandBus commandBus;

    public ExaminationOutcomeController(QueryBus queryBus, CommandBus commandBus) {
        this.queryBus = queryBus;
        this.commandBus = commandBus;
    }


    /**
     * Outcomes graded but not yet resolved by the authenticated student
     * (awaiting accept/refuse/confirm).
     */
    @GetMapping
    public ResponseEntity<List<ExaminationOutcomeDto>> getPendingOutcomes(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetOutcomesQuery(principal.getName())));
    }


    /**
     * A single outcome by id, only if it belongs to the authenticated
     * student (403 otherwise).
     */
    @GetMapping(path = "/{id}")
    public ResponseEntity<ExaminationOutcomeDto> getOutcome(Principal principal, @PathVariable Long id) {
        return ResponseEntity.ok(queryBus.dispatch(new GetOutcomeByIdQuery(principal.getName(), id)));
    }


    /**
     * Resolves a graded outcome without registering it in the booklet:
     * refusing a passing grade, or acknowledging an insufficient/absent
     * result. The outcome is kept (accepted = true), never deleted.
     */
    @PostMapping(path = "/{id}/resolve")
    public ResponseEntity<ExaminationOutcomeDto> resolveOutcome(
        Principal principal,
        @PathVariable Long id,
        @RequestBody(required = false) ResolveOutcomeRequest request
    ) {
        String message = request != null ? request.message() : null;
        return ResponseEntity.ok(commandBus.dispatch(new ResolveOutcomeCommand(principal.getName(), id, message)));
    }


    /**
     * Deletes a single outcome by id, only if it belongs to the authenticated
     * student (403 otherwise).
     */
    @DeleteMapping(path = "/{id}/delete")
    public ResponseEntity<Void> deleteOutcome(Principal principal, @PathVariable Long id) {
        return ResponseEntity.ok(commandBus.dispatch(new DeleteOutcomeCommand(principal.getName(), id)));
    }

    public record ResolveOutcomeRequest(@Size(max = ExaminationOutcome.MESSAGE_MAX_LENGTH) String message) {}


}
