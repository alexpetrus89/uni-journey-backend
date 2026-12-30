package com.alex.unijourneybackend.modules.degree_change.web.controller;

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
import com.alex.unijourneybackend.modules.degree_change.application.command.accept.AcceptDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.command.reject.RejectDegreeChangeCommand;
import com.alex.unijourneybackend.modules.degree_change.application.query.getdesk.GetRequestsToEvaluateQuery;
import com.alex.unijourneybackend.modules.degree_change.application.query.getfiletoevaluate.GetFileToEvaluateQuery;
import com.alex.unijourneybackend.modules.degree_change.application.query.getsheet.GetEvaluationSheetQuery;
import com.alex.unijourneybackend.modules.degree_change.web.dto.AcceptanceRequest;
import com.alex.unijourneybackend.modules.degree_change.web.dto.RejectionRequest;
import com.alex.unijourneybackend.modules.degree_change.web.model.DegreeChangeDeskAssembler;
import com.alex.unijourneybackend.modules.degree_change.web.model.EvaluationSheetModel;
import com.alex.unijourneybackend.modules.degree_change.web.model.RequestToEvaluateModel;

import jakarta.validation.Valid;

/**
 * The requests to change degree course, for the professor who evaluates those of the destination (HAL). The address only asks for a
 * professor: the duty is checked at every call, and without it a request does not exist (404).
 */
@RestController
@RequestMapping("/api/v1/teaching/degree-changes")
public class DegreeChangeDeskController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final DegreeChangeDeskAssembler assembler;

    public DegreeChangeDeskController(CommandBus commandBus, QueryBus queryBus, DegreeChangeDeskAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    @GetMapping
    public ResponseEntity<CollectionModel<RequestToEvaluateModel>> getDesk(Principal principal) {
        return ResponseEntity.ok(CollectionModel.of(
            queryBus.dispatch(new GetRequestsToEvaluateQuery(principal.getName())).stream().map(assembler::toModel).toList(),
            linkTo(methodOn(DegreeChangeDeskController.class).getDesk(null)).withSelfRel()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EvaluationSheetModel> getSheet(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(queryBus.dispatch(new GetEvaluationSheetQuery(principal.getName(), id))));
    }

    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<byte[]> download(@PathVariable UUID id, @PathVariable UUID attachmentId, Principal principal) {
        return AttachmentResponses.download(queryBus.dispatch(new GetFileToEvaluateQuery(principal.getName(), id, attachmentId)));
    }

    @PostMapping("/{id}/acceptance")
    public ResponseEntity<EvaluationSheetModel> accept(@PathVariable UUID id, @Valid @RequestBody AcceptanceRequest request, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(new AcceptDegreeChangeCommand(
            principal.getName(), id, request.entryYear(), request.note(), request.toRecognitions()))));
    }

    @PostMapping("/{id}/rejection")
    public ResponseEntity<EvaluationSheetModel> reject(@PathVariable UUID id, @Valid @RequestBody RejectionRequest request, Principal principal) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new RejectDegreeChangeCommand(principal.getName(), id, request.reasons()))));
    }
}
