package com.alex.unijourneybackend.modules.curriculum.application.command.publish;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class PublishCurriculumHandler implements CommandHandler<PublishCurriculumCommand, CurriculumDeskView> {

    private final CurriculumDesk desk;

    public PublishCurriculumHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDeskView handle(PublishCurriculumCommand command) {
        return desk.publish(command.username(), command.id(), command.version());
    }
}
