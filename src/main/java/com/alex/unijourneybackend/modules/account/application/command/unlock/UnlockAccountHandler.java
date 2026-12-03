package com.alex.unijourneybackend.modules.account.application.command.unlock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class UnlockAccountHandler implements CommandHandler<UnlockAccountCommand, AccountView> {

    private final AccountAdministration administration;
    private final AccountManagement management;
    private final AccountViewAssembler assembler;

    public UnlockAccountHandler(AccountAdministration administration, AccountManagement management, AccountViewAssembler assembler) {
        this.administration = administration;
        this.management = management;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public AccountView handle(UnlockAccountCommand command) {
        UserId actor = administration.requireOtherAccount(command.actorUsername(), command.id());
        management.unlock(command.id());
        return assembler.assemble(command.id(), actor);
    }
}
