package com.alex.unijourneybackend.modules.curriculum.application.command.revise;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class ReviseCurriculumHandler implements CommandHandler<ReviseCurriculumCommand, CurriculumDraftView> {

    private final CurriculumDesk desk;

    public ReviseCurriculumHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDraftView handle(ReviseCurriculumCommand command) {
        return desk.revise(command.username(), command.id());
    }
}
