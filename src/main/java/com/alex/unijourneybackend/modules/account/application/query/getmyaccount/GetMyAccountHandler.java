package com.alex.unijourneybackend.modules.account.application.query.getmyaccount;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;

@Service
public class GetMyAccountHandler implements QueryHandler<GetMyAccountQuery, MyAccountView> {

    private final AccountViewAssembler assembler;

    public GetMyAccountHandler(AccountViewAssembler assembler) {
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public MyAccountView handle(GetMyAccountQuery query) {
        return assembler.assembleOwn(Objects.requireNonNull(query.username(), "username must not be null"));
    }


}
