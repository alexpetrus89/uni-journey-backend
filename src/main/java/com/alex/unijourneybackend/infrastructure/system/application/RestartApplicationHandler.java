package com.alex.unijourneybackend.infrastructure.system.application;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.infrastructure.system.SystemControlPin;
import com.alex.unijourneybackend.infrastructure.system.UniJourneySystemManager;

@Service
public class RestartApplicationHandler implements CommandHandler<RestartApplicationCommand, Void> {

    private final UniJourneySystemManager system;
    private final SystemControlPin pin;

    public RestartApplicationHandler(UniJourneySystemManager system, SystemControlPin pin) {
        this.system = system;
        this.pin = pin;
    }

    @Override
    public Void handle(RestartApplicationCommand command) {
        Authentication actor = SecurityContextHolder.getContext().getAuthentication();
        pin.verify(actor != null ? actor.getName() : null, command.pin());
        system.restart();
        return null;
    }


}
