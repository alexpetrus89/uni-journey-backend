package com.alex.unijourneybackend.modules.account;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.account.application.command.updatecontact.UpdateMyContactDetailsCommand;
import com.alex.unijourneybackend.modules.account.application.command.updatecontact.UpdateMyContactDetailsHandler;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class UpdateMyContactDetailsHandlerTest {

    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final AccountManagement management = mock(AccountManagement.class);
    private final AccountViewAssembler assembler = mock(AccountViewAssembler.class);

    @Test
    void updatesTheCallersOwnAccountOnly() {
        UserId id = UserId.newId();
        when(accounts.requireByUsername("mario.rossi@example.com")).thenReturn(new AccountSummary(
            id, "mario.rossi@example.com", "Mario", "Rossi", LocalDate.of(1980, 5, 15), 45, "RSSMRA80E15H501Z",
            "+393331234567", "Via Roma 1", "Milano", "IT", "20121", Set.of(RoleType.STUDENT)));

        new UpdateMyContactDetailsHandler(accounts, management, assembler).handle(new UpdateMyContactDetailsCommand(
            "mario.rossi@example.com", "Via Po 2", "10121", "Torino", "IT", " +390111234567 "));

        verify(management).updateContactDetails(eq(id),
            eq(new Address("Via Po 2", "Torino", "IT", "10121")), eq(new PhoneNumber("+390111234567")));
        verify(assembler).assembleOwn("mario.rossi@example.com");
    }
}
