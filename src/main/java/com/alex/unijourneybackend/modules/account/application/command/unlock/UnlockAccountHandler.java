package com.alex.unijourneybackend.modules.account.application.command.unlock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class UnlockAccountHandler implements CommandHandler<UnlockAccountCommand, AccountView> {

    private final AccountAdministration administration;
    private final AccountManagement management;
    private final AccountViewAssembler assembler;
    private final PendingDomainEventsPublisher publisher;

    public UnlockAccountHandler(
        AccountAdministration administration,
        AccountManagement management,
        AccountViewAssembler assembler,
        PendingDomainEventsPublisher publisher
    ) {
        this.administration = administration;
        this.management = management;
        this.assembler = assembler;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public AccountView handle(UnlockAccountCommand command) {
        UserId actor = administration.requireOtherAccount(command.actorUsername(), command.id());
        User user = management.unlock(command.id());
        publisher.publish(user);   // AccountUnlockedEvent: the holder is told by e-mail
        return assembler.assemble(command.id(), actor);
    }


}
