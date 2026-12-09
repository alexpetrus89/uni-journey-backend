package com.alex.unijourneybackend.modules.account.application.query.getaccount;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;

@Service
public class GetAccountHandler implements QueryHandler<GetAccountQuery, AccountView> {

    private final AccountAdministration administration;
    private final AccountViewAssembler assembler;

    public GetAccountHandler(AccountAdministration administration, AccountViewAssembler assembler) {
        this.administration = administration;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public AccountView handle(GetAccountQuery query) {
        return assembler.assemble(query.id(), administration.actor(query.actorUsername()));
    }


}
