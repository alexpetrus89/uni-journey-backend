package com.alex.unijourneybackend.modules.curriculum.application.command.offeragain;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumDesk;

@Service
public class OfferCurriculumAgainHandler implements CommandHandler<OfferCurriculumAgainCommand, CurriculumDeskView> {

    private final CurriculumDesk desk;

    public OfferCurriculumAgainHandler(CurriculumDesk desk) {
        this.desk = desk;
    }

    @Override
    public CurriculumDeskView handle(OfferCurriculumAgainCommand command) {
        return desk.offerAgain(command.username(), command.id());
    }
}
