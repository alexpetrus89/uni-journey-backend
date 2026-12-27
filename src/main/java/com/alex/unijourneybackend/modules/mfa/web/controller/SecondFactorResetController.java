package com.alex.unijourneybackend.modules.mfa.web.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.modules.mfa.application.command.reset.ResetSecondFactorCommand;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The super admin helps an admin who lost phone and recovery codes (AdminAreaAuthorizationManager: {@code /admins/**}). */
@RestController
@RequestMapping("/api/v1/admins/{id}/second-factor")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class SecondFactorResetController {

    private final CommandBus commandBus;

    public SecondFactorResetController(CommandBus commandBus) { this.commandBus = commandBus; }

    @DeleteMapping
    public ResponseEntity<Void> reset(@PathVariable UserId id) {
        commandBus.dispatch(new ResetSecondFactorCommand(id));
        return ResponseEntity.noContent().build();
    }
}
