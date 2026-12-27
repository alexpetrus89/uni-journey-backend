package com.alex.unijourneybackend.modules.mfa.application.command.verify;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorNotice;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;

/** Not transactional on purpose: the wrong attempt is committed by the service before the error is thrown. */
@Service
public class VerifySecondFactorHandler implements CommandHandler<VerifySecondFactorCommand, Void> {

    private final SecondFactorService service;
    private final SecondFactorNotice notice;

    public VerifySecondFactorHandler(SecondFactorService service, SecondFactorNotice notice) {
        this.service = service;
        this.notice = notice;
    }

    @Override
    public Void handle(VerifySecondFactorCommand command) {
        switch (service.verify(command.username(), command.method(), command.code())) {
            case ACCEPTED -> {
                if (command.method() == SecondFactorMethod.RECOVERY_CODE)
                    notice.send(command.username(), SecondFactorNotice.Change.RECOVERY_CODE_USED);
            }
            case WRONG -> throw new SecondFactorException(ErrorCode.SECOND_FACTOR_INVALID);
            case LOCKED -> throw new SecondFactorException(ErrorCode.SECOND_FACTOR_LOCKED);
            case NOT_ENROLLED -> throw new SecondFactorException(ErrorCode.SECOND_FACTOR_SETUP_REQUIRED);
        }
        return null;
    }
}
