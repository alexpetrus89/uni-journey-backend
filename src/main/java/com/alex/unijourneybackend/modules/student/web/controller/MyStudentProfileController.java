package com.alex.unijourneybackend.modules.student.web.controller;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.modules.student.application.command.addprofile.AddMyStudentProfileCommand;
import com.alex.unijourneybackend.modules.student.web.dto.AddStudentProfileRequest;
import com.alex.unijourneybackend.modules.user.application.readmodel.AccountRolesView;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;

import jakarta.validation.Valid;

/**
 * Self-service: the logged-in account (any active role, or none) adds a student profile.
 * The response lists the account's roles; the session picks them up at the next /auth/me.
 */
@RestController
@RequestMapping("/api/v1/me/profiles/student")
public class MyStudentProfileController {

    private final CommandBus commandBus;

    public MyStudentProfileController(CommandBus commandBus) {
        this.commandBus = commandBus;
    }

    @PostMapping
    public ResponseEntity<AccountRolesView> addStudentProfile(@Valid @RequestBody AddStudentProfileRequest request, Principal principal) {
        AccountRolesView roles = commandBus.dispatch(new AddMyStudentProfileCommand(principal.getName(), request.degreeCourseName(), request.curriculum(), request.ordering(),
            ExternalDegreeRequest.toDomain(request.externalDegree())));
        return ResponseEntity.status(HttpStatus.CREATED).body(roles);
    }


}
