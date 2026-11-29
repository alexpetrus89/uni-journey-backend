package com.alex.unijourneybackend.modules.examination_appeal.application.command.delete;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;

@Service
public class DeleteAppealHandler implements CommandHandler<DeleteAppealCommand, Void> {

    private final ExaminationAppealRepositoryPort port;
    private final ProfessorAppealAccess access;

    public DeleteAppealHandler(ExaminationAppealRepositoryPort port, ProfessorAppealAccess access) {
        this.port = port;
        this.access = access;
    }

    @Override
    @Transactional
    public Void handle(DeleteAppealCommand command) {
        ExaminationAppeal appeal = access.managedAppeal(access.professor(command.username()), command.appealId());
        appeal.assertDeletable();
        port.delete(appeal);
        return null;
    }


}
