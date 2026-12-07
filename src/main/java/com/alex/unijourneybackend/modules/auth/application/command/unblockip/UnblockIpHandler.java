package com.alex.unijourneybackend.modules.auth.application.command.unblockip;

import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;

@Service
public class UnblockIpHandler implements CommandHandler<UnblockIpCommand, Void> {

    private final LoginAttemptService attempts;

    public UnblockIpHandler(LoginAttemptService attempts) {
        this.attempts = attempts;
    }

    /** @throws NoSuchElementException (404) when the IP is not blocked, e.g. its block just expired */
    @Override
    public Void handle(UnblockIpCommand command) {
        if (!attempts.unblockIp(command.ip()))
            throw new NoSuchElementException("IP " + command.ip() + " is not blocked");
        return null;
    }
}
