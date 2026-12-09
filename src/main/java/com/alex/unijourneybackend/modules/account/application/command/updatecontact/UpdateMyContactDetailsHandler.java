package com.alex.unijourneybackend.modules.account.application.command.updatecontact;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;

@Service
public class UpdateMyContactDetailsHandler implements CommandHandler<UpdateMyContactDetailsCommand, MyAccountView> {

    private final AccountDirectory accounts;
    private final AccountManagement management;
    private final AccountViewAssembler assembler;

    public UpdateMyContactDetailsHandler(AccountDirectory accounts, AccountManagement management, AccountViewAssembler assembler) {
        this.accounts = accounts;
        this.management = management;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public MyAccountView handle(UpdateMyContactDetailsCommand command) {
        String username = Objects.requireNonNull(command.username(), "username must not be null");
        management.updateContactDetails(
            accounts.requireByUsername(username).id(),
            new Address(command.street(), command.city(), command.country(), command.zipCode()),
            new PhoneNumber(command.phone().trim())
        );
        return assembler.assembleOwn(username);
    }


}
