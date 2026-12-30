package com.alex.unijourneybackend.modules.curriculum.application.command.createdraft;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class CreateCurriculumDraftHandler implements CommandHandler<CreateCurriculumDraftCommand, CurriculumDraftView> {

    private final CurriculumDesk desk;

    public CreateCurriculumDraftHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDraftView handle(CreateCurriculumDraftCommand command) {
        return desk.create(command.username(), command.degreeCourse(), command.name(), command.description(), command.copyOf());
    }
}
