package com.alex.unijourneybackend.modules.professor_duty.application.command.withdraw;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.application.service.ProfessorDutyService;

@Service
public class WithdrawDutyHandler implements CommandHandler<WithdrawDutyCommand, List<DutyView>> {

    private final ProfessorDutyService duties;

    public WithdrawDutyHandler(ProfessorDutyService duties) {
        this.duties = duties;
    }

    @Override
    public List<DutyView> handle(WithdrawDutyCommand command) {
        return duties.withdraw(command.degreeCourseId(), command.duty(), command.professorCode());
    }
}
