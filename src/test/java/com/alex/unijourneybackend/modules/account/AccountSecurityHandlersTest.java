package com.alex.unijourneybackend.modules.account;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.SelfActionForbiddenException;
import com.alex.unijourneybackend.modules.account.application.command.resetpassword.ResetAccountPasswordCommand;
import com.alex.unijourneybackend.modules.account.application.command.resetpassword.ResetAccountPasswordHandler;
import com.alex.unijourneybackend.modules.account.application.command.unlock.UnlockAccountCommand;
import com.alex.unijourneybackend.modules.account.application.command.unlock.UnlockAccountHandler;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class AccountSecurityHandlersTest {

    private static final String ADMIN = "admin@example.com";
    private static final UserId ADMIN_ID = UserId.newId();
    private static final UserId TARGET = UserId.newId();

    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final AccountManagement management = mock(AccountManagement.class);
    private final AccountViewAssembler assembler = mock(AccountViewAssembler.class);
    private final PendingDomainEventsPublisher publisher = mock(PendingDomainEventsPublisher.class);
    private final AccountAdministration administration = new AccountAdministration(accounts);

    @BeforeEach
    void setUp() {
        when(accounts.requireByUsername(ADMIN)).thenReturn(new AccountSummary(ADMIN_ID, ADMIN, "Ada", "Admin",
            LocalDate.of(1980, 1, 1), 46, "DMNDAA80A41H501X", "+390000000000", "Via Roma 1", "Roma", "IT", "00100",
            Set.of(RoleType.ADMIN)));
    }

    @Test
    void anAdministratorUnlocksSomeoneElsesAccountAndTheHolderIsNotified() {
        User user = mock(User.class);
        when(management.unlock(any())).thenReturn(user);

        new UnlockAccountHandler(administration, management, assembler, publisher).handle(new UnlockAccountCommand(ADMIN, TARGET));

        verify(management).unlock(TARGET);
        verify(publisher).publish(user);
        verify(assembler).assemble(TARGET, ADMIN_ID);
    }

    @Test
    void aPasswordResetPublishesTheEventThatSendsTheLink() {
        User user = mock(User.class);
        when(management.requirePasswordReset(any())).thenReturn(user);

        new ResetAccountPasswordHandler(administration, management, assembler, publisher)
            .handle(new ResetAccountPasswordCommand(ADMIN, TARGET));

        verify(management).requirePasswordReset(TARGET);
        verify(publisher).publish(user);
    }

    @Test
    void nothingCanBeDoneOnOnesOwnAccount() {
        assertThatThrownBy(() -> new UnlockAccountHandler(administration, management, assembler, publisher)
            .handle(new UnlockAccountCommand(ADMIN, ADMIN_ID))).isInstanceOf(SelfActionForbiddenException.class);
        assertThatThrownBy(() -> new ResetAccountPasswordHandler(administration, management, assembler, publisher)
            .handle(new ResetAccountPasswordCommand(ADMIN, ADMIN_ID))).isInstanceOf(SelfActionForbiddenException.class);
        verifyNoInteractions(management);
    }
}
