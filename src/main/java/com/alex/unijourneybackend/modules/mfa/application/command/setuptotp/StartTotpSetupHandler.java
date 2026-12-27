package com.alex.unijourneybackend.modules.mfa.application.command.setuptotp;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.mfa.application.api.TotpSetup;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class StartTotpSetupHandler implements CommandHandler<StartTotpSetupCommand, TotpSetup> {

    private final SecondFactorService service;

    public StartTotpSetupHandler(SecondFactorService service) { this.service = service; }

    @Override
    public TotpSetup handle(StartTotpSetupCommand command) { return service.startTotp(command.username(), command.proved()); }
}
