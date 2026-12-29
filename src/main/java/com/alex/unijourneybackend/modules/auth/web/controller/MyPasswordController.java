package com.alex.unijourneybackend.modules.auth.web.controller;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.modules.auth.application.command.changepassword.ChangePasswordCommand;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

/** The signed-in holder changes the password. Who has forgotten it uses the link by e-mail. */
@RestController
@RequestMapping("/api/v1/me/password")
public class MyPasswordController {

    private final CommandBus commandBus;

    public MyPasswordController(CommandBus commandBus) {
        this.commandBus = commandBus;
    }

    @Operation(summary = "Change the password, giving the current one; every session of the account ends")
    @ApiResponse(responseCode = "204", description = "Changed: sign in again")
    @ApiResponse(responseCode = "403", description = "The current password is wrong (CURRENT_PASSWORD_INVALID)")
    @ApiResponse(responseCode = "409", description = "One of the last passwords (PASSWORD_REUSED)")
    @ApiResponse(responseCode = "429", description = "Too many wrong passwords")
    @PutMapping
    public ResponseEntity<Void> change(@RequestBody ChangePasswordRequest request, Principal principal) {
        commandBus.dispatch(new ChangePasswordCommand(principal.getName(), request.currentPassword(), request.newPassword()));
        return ResponseEntity.noContent().build();
    }

    /** Validated on the command. */
    public record ChangePasswordRequest(String currentPassword, String newPassword) {}
}
