package com.alex.unijourneybackend.modules.professor.web.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.modules.professor.application.command.invite.CreateProfessorInvitationCommand;
import com.alex.unijourneybackend.modules.professor.web.dto.request.CreateProfessorInvitationRequest;
import com.alex.unijourneybackend.modules.professor.web.dto.response.ProfessorInvitationResponse;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/professors/invitations")
@PreAuthorize("hasRole('ADMIN')")
public class ProfessorInvitationController {

    private final CommandBus commandBus;

    public ProfessorInvitationController(CommandBus commandBus) {
        this.commandBus = commandBus;
    }

    @Operation(summary = "Issue a single-use invitation code for a professor's public registration")
    @PostMapping
    public ResponseEntity<ProfessorInvitationResponse> create(
        @Valid @RequestBody CreateProfessorInvitationRequest request,
        Principal principal
    ) {
        ProfessorInvitationResponse response = commandBus.dispatch(
            new CreateProfessorInvitationCommand(request.email(), principal.getName()));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
