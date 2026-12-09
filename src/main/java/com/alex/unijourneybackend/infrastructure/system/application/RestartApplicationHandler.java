package com.alex.unijourneybackend.infrastructure.system.application;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.infrastructure.system.UniJourneySystemManager;

@Service
public class RestartApplicationHandler implements CommandHandler<RestartApplicationCommand, Void> {

    private final UniJourneySystemManager system;

    public RestartApplicationHandler(UniJourneySystemManager system) {
        this.system = system;
    }

    @Override
    public Void handle(RestartApplicationCommand command) {
        system.restart();
        return null;
    }


}
