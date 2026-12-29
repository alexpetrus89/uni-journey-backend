package com.alex.unijourneybackend.modules.password.web.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.web.device.DeviceRecognition;
import com.alex.unijourneybackend.modules.password.application.command.reset.ResetPasswordCommand;
import com.alex.unijourneybackend.modules.password.application.command.send.SendPasswordResetCommand;
import com.alex.unijourneybackend.modules.password.web.dto.ForgotPasswordRequest;
import com.alex.unijourneybackend.modules.password.web.dto.ResetPasswordRequest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/v1/password")
public class PasswordResetController {

    private final CommandBus commandBus;
    private final DeviceRecognition devices;

    public PasswordResetController(CommandBus commandBus, DeviceRecognition devices) {
        this.commandBus = commandBus;
        this.devices = devices;
    }

    @PostMapping("/forgot")
    public ResponseEntity<Void> requestReset(@Valid @RequestBody ForgotPasswordRequest request) {
        commandBus.dispatch(new SendPasswordResetCommand(request.email()));
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset")
    public ResponseEntity<Void> reset(
        @Valid @RequestBody ResetPasswordRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        String username = commandBus.dispatch(new ResetPasswordCommand(request.token(), request.password()));
        // the link proved who they are: the sign-in that follows, from here, is not held up by others' failures
        devices.remember(username, httpRequest, httpResponse);
        return ResponseEntity.ok().build();
    }


}

