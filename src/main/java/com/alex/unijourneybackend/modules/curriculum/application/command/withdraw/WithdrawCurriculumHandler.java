package com.alex.unijourneybackend.modules.curriculum.application.command.withdraw;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class WithdrawCurriculumHandler implements CommandHandler<WithdrawCurriculumCommand, CurriculumDeskView> {

    private final CurriculumDesk desk;

    public WithdrawCurriculumHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDeskView handle(WithdrawCurriculumCommand command) {
        return desk.withdraw(command.username(), command.id());
    }
}
