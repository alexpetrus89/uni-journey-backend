package com.alex.unijourneybackend.modules.professor.web.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.modules.professor.application.command.addprofile.AddMyProfessorProfileCommand;
import com.alex.unijourneybackend.modules.professor.web.dto.request.AddProfessorProfileRequest;
import com.alex.unijourneybackend.modules.user.application.readmodel.AccountRolesView;

import jakarta.validation.Valid;

/**
 * Self-service: the logged-in account (any active role, or none) adds a professor profile with an
 * invitation code. The response lists the account's roles.
 */
@RestController
@RequestMapping("/api/v1/me/profiles/professor")
public class MyProfessorProfileController {

    private final CommandBus commandBus;

    public MyProfessorProfileController(CommandBus commandBus) {
        this.commandBus = commandBus;
    }

    @PostMapping
    public ResponseEntity<AccountRolesView> addProfessorProfile(
        @Valid @RequestBody AddProfessorProfileRequest request,
        Principal principal
    ) {
        AccountRolesView roles = commandBus.dispatch(
            new AddMyProfessorProfileCommand(principal.getName(), request.invitationCode()));
        return ResponseEntity.status(HttpStatus.CREATED).body(roles);
    }
}
