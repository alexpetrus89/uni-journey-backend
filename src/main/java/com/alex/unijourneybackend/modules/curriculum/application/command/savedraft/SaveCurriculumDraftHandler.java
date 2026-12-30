package com.alex.unijourneybackend.modules.curriculum.application.command.savedraft;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class SaveCurriculumDraftHandler implements CommandHandler<SaveCurriculumDraftCommand, CurriculumDraftView> {

    private final CurriculumDesk desk;

    public SaveCurriculumDraftHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDraftView handle(SaveCurriculumDraftCommand command) {
        return desk.save(command.username(), command.id(), command.version(), command.name(), command.description(),
            command.courses(), command.slots());
    }
}
