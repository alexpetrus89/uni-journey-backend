package com.alex.unijourneybackend.modules.mfa.application.command.registerpasskey;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorNotice;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class RegisterPasskeyHandler implements CommandHandler<RegisterPasskeyCommand, RecoveryCodes> {

    private final SecondFactorService service;
    private final SecondFactorNotice notice;

    public RegisterPasskeyHandler(SecondFactorService service, SecondFactorNotice notice) {
        this.service = service;
        this.notice = notice;
    }

    @Override
    public RecoveryCodes handle(RegisterPasskeyCommand command) {
        RecoveryCodes codes = new RecoveryCodes(service.registerPasskey(
            command.username(), command.label(), command.challenge(), command.answer(), command.proved()));
        notice.send(command.username(), SecondFactorNotice.Change.PASSKEY_ADDED);
        return codes;
    }
}
