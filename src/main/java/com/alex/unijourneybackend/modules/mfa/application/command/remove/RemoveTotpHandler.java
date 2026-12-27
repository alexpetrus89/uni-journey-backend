package com.alex.unijourneybackend.modules.mfa.application.command.remove;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorNotice;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class RemoveTotpHandler implements CommandHandler<RemoveTotpCommand, Void> {

    private final SecondFactorService service;
    private final SecondFactorNotice notice;

    public RemoveTotpHandler(SecondFactorService service, SecondFactorNotice notice) {
        this.service = service;
        this.notice = notice;
    }

    @Override
    public Void handle(RemoveTotpCommand command) {
        service.removeTotp(command.username(), command.proved());
        notice.send(command.username(), SecondFactorNotice.Change.APP_REMOVED);
        return null;
    }
}
