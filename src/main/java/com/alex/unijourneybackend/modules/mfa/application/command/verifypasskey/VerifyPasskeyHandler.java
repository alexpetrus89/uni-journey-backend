package com.alex.unijourneybackend.modules.mfa.application.command.verifypasskey;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class VerifyPasskeyHandler implements CommandHandler<VerifyPasskeyCommand, Void> {

    private final SecondFactorService service;

    public VerifyPasskeyHandler(SecondFactorService service) { this.service = service; }

    @Override
    public Void handle(VerifyPasskeyCommand command) {
        service.verifyPasskey(command.username(), command.challenge(), command.answer());
        return null;
    }
}
