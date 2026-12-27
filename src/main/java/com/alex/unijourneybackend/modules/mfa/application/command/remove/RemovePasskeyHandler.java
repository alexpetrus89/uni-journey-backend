package com.alex.unijourneybackend.modules.mfa.application.command.remove;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorNotice;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class RemovePasskeyHandler implements CommandHandler<RemovePasskeyCommand, Void> {

    private final SecondFactorService service;
    private final SecondFactorNotice notice;

    public RemovePasskeyHandler(SecondFactorService service, SecondFactorNotice notice) {
        this.service = service;
        this.notice = notice;
    }

    @Override
    public Void handle(RemovePasskeyCommand command) {
        if (service.removePasskey(command.username(), command.passkeyId(), command.proved()))
            notice.send(command.username(), SecondFactorNotice.Change.PASSKEY_REMOVED);
        return null;
    }
}
