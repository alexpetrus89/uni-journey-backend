package com.alex.unijourneybackend.infrastructure.system.application;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.infrastructure.system.UniJourneySystemManager;

@Service
public class ShutdownApplicationHandler implements CommandHandler<ShutdownApplicationCommand, Void> {

    private final UniJourneySystemManager system;

    public ShutdownApplicationHandler(UniJourneySystemManager system) {
        this.system = system;
    }

    @Override
    public Void handle(ShutdownApplicationCommand command) {
        system.shutdown();
        return null;
    }


}
