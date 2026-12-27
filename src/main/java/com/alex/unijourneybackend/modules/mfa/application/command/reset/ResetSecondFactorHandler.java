package com.alex.unijourneybackend.modules.mfa.application.command.reset;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.port.out.AccountSessionsPort;
import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccess;
import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorNotice;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

/** Not for the super admin (docs/runbooks/second-factor.md). Idempotent. The account's sessions end: whoever holds one may be the reason for the reset. */
@Service
public class ResetSecondFactorHandler implements CommandHandler<ResetSecondFactorCommand, Void> {

    private final SecondFactorService service;
    private final SecondFactorNotice notice;
    private final AccountDirectory accounts;
    private final AccountSessionsPort sessions;
    private final AdminAccess admins;

    public ResetSecondFactorHandler(
        SecondFactorService service,
        SecondFactorNotice notice,
        AccountDirectory accounts,
        AccountSessionsPort sessions,
        AdminAccess admins
    ) {
        this.service = service;
        this.notice = notice;
        this.accounts = accounts;
        this.sessions = sessions;
        this.admins = admins;
    }

    @Override
    public Void handle(ResetSecondFactorCommand command) {
        AccountSummary account = accounts.requireById(command.accountId());
        if (admins.forUsername(account.username()).filter(AdminAccessView::superAdmin).isPresent())
            throw new SecondFactorException(ErrorCode.SUPER_ADMIN_PROTECTED);
        if (service.reset(account.id())) {
            sessions.endAllSessions(account.username());
            notice.send(account.id(), SecondFactorNotice.Change.RESET);
        }
        return null;
    }


}
