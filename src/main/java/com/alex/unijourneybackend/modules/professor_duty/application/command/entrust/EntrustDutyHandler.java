package com.alex.unijourneybackend.modules.professor_duty.application.command.entrust;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.application.service.ProfessorDutyService;

@Service
public class EntrustDutyHandler implements CommandHandler<EntrustDutyCommand, List<DutyView>> {

    private final ProfessorDutyService duties;

    public EntrustDutyHandler(ProfessorDutyService duties) {
        this.duties = duties;
    }

    @Override
    public List<DutyView> handle(EntrustDutyCommand command) {
        return duties.entrust(command.degreeCourseId(), command.duty(), command.professorCode());
    }
}
