package com.alex.unijourneybackend.modules.curriculum.application.command.discarddraft;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class DiscardCurriculumDraftHandler implements CommandHandler<DiscardCurriculumDraftCommand, Void> {

    private final CurriculumDesk desk;

    public DiscardCurriculumDraftHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public Void handle(DiscardCurriculumDraftCommand command) {
        desk.discard(command.username(), command.id());
        return null;
    }
}
