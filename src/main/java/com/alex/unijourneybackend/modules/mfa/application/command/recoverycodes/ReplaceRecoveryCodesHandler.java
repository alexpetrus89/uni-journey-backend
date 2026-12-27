package com.alex.unijourneybackend.modules.mfa.application.command.recoverycodes;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorNotice;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class ReplaceRecoveryCodesHandler implements CommandHandler<ReplaceRecoveryCodesCommand, RecoveryCodes> {

    private final SecondFactorService service;
    private final SecondFactorNotice notice;

    public ReplaceRecoveryCodesHandler(SecondFactorService service, SecondFactorNotice notice) {
        this.service = service;
        this.notice = notice;
    }

    @Override
    public RecoveryCodes handle(ReplaceRecoveryCodesCommand command) {
        RecoveryCodes codes = new RecoveryCodes(service.replaceRecoveryCodes(command.username(), command.proved()));
        notice.send(command.username(), SecondFactorNotice.Change.CODES_REPLACED);
        return codes;
    }
}
