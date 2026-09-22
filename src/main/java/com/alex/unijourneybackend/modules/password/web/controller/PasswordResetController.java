package com.alex.unijourneybackend.modules.password.web.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.modules.password.application.command.reset.ResetPasswordCommand;
import com.alex.unijourneybackend.modules.password.application.command.reset.ResetPasswordHandler;
import com.alex.unijourneybackend.modules.password.application.command.send.SendPasswordResetCommand;
import com.alex.unijourneybackend.modules.password.application.command.send.SendPasswordResetHandler;
import com.alex.unijourneybackend.modules.password.web.dto.ForgotPasswordRequest;
import com.alex.unijourneybackend.modules.password.web.dto.ResetPasswordRequest;

import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/v1/password")
public class PasswordResetController {

    private final ResetPasswordHandler resetHandler;
    private final SendPasswordResetHandler sendHandler;

    public PasswordResetController(
        ResetPasswordHandler resetHandler,
        SendPasswordResetHandler sendHandler
    ) {
        this.resetHandler = resetHandler;
        this.sendHandler = sendHandler;
    }

    @PostMapping("/forgot")
    public ResponseEntity<Void> requestReset(@Valid @RequestBody ForgotPasswordRequest request) {
        sendHandler.handle(new SendPasswordResetCommand(request.email()));
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset")
    public ResponseEntity<Void> reset(@Valid @RequestBody ResetPasswordRequest request) {
        resetHandler.handle(new ResetPasswordCommand(request.token(), request.password()));
        return ResponseEntity.ok().build();
    }


}

