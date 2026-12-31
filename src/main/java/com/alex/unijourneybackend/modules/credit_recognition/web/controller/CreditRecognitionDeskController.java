package com.alex.unijourneybackend.modules.credit_recognition.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.UUID;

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
import com.alex.unijourneybackend.modules.credit_recognition.application.command.recognize.RecognizeCreditsCommand;
import com.alex.unijourneybackend.modules.credit_recognition.application.command.reject.RejectCreditsCommand;
import com.alex.unijourneybackend.modules.credit_recognition.application.query.getdesk.GetCreditDeskQuery;
import com.alex.unijourneybackend.modules.credit_recognition.application.query.getsheet.GetCreditSheetQuery;
import com.alex.unijourneybackend.modules.credit_recognition.web.dto.RecognizeCreditsRequest;
import com.alex.unijourneybackend.modules.credit_recognition.web.dto.RejectCreditsRequest;
import com.alex.unijourneybackend.modules.credit_recognition.web.model.CreditDeskAssembler;
import com.alex.unijourneybackend.modules.credit_recognition.web.model.CreditSheetModel;
import com.alex.unijourneybackend.modules.credit_recognition.web.model.CreditsToEvaluateModel;

import jakarta.validation.Valid;

/**
 * The credits already earned by who enrolled in a second master, for the professor who evaluates those of the degree course (HAL). The
 * address only asks for a professor: the duty is checked at every call, and without it a file does not exist (404).
 */
@RestController
@RequestMapping("/api/v1/teaching/credit-recognitions")
public class CreditRecognitionDeskController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final CreditDeskAssembler assembler;

    public CreditRecognitionDeskController(CommandBus commandBus, QueryBus queryBus, CreditDeskAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    @GetMapping
    public ResponseEntity<CollectionModel<CreditsToEvaluateModel>> getDesk(Principal principal) {
        return ResponseEntity.ok(CollectionModel.of(
            queryBus.dispatch(new GetCreditDeskQuery(principal.getName())).stream().map(assembler::toModel).toList(),
            linkTo(methodOn(CreditRecognitionDeskController.class).getDesk(null)).withSelfRel()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CreditSheetModel> getSheet(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(queryBus.dispatch(new GetCreditSheetQuery(principal.getName(), id))));
    }

    @PostMapping("/{id}/recognition")
    public ResponseEntity<CreditSheetModel> recognize(@PathVariable UUID id, @Valid @RequestBody RecognizeCreditsRequest request, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new RecognizeCreditsCommand(principal.getName(), id, request.note(), request.toRecognitions()))));
    }

    @PostMapping("/{id}/rejection")
    public ResponseEntity<CreditSheetModel> reject(@PathVariable UUID id, @Valid @RequestBody RejectCreditsRequest request, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new RejectCreditsCommand(principal.getName(), id, request.reasons()))));
    }
}
