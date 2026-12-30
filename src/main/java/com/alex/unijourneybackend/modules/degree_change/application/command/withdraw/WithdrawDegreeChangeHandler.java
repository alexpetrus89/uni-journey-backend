package com.alex.unijourneybackend.modules.degree_change.application.command.withdraw;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class WithdrawDegreeChangeHandler implements CommandHandler<WithdrawDegreeChangeCommand, DegreeChangeView> {

    private final DegreeChangeService service;

    public WithdrawDegreeChangeHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public DegreeChangeView handle(WithdrawDegreeChangeCommand command) {
        return service.withdraw(command.username(), command.id());
    }
}
