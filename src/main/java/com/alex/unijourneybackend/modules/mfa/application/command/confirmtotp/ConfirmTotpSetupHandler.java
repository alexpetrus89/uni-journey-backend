package com.alex.unijourneybackend.modules.mfa.application.command.confirmtotp;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorNotice;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class ConfirmTotpSetupHandler implements CommandHandler<ConfirmTotpSetupCommand, RecoveryCodes> {

    private final SecondFactorService service;
    private final SecondFactorNotice notice;

    public ConfirmTotpSetupHandler(SecondFactorService service, SecondFactorNotice notice) {
        this.service = service;
        this.notice = notice;
    }

    @Override
    public RecoveryCodes handle(ConfirmTotpSetupCommand command) {
        RecoveryCodes codes = service.confirmTotp(command.username(), command.code(), command.proved())
            .map(RecoveryCodes::new)
            .orElseThrow(() -> new SecondFactorException(ErrorCode.SECOND_FACTOR_INVALID));
        notice.send(command.username(), SecondFactorNotice.Change.ENABLED);
        return codes;
    }
}
