package com.alex.unijourneybackend.modules.mfa.application.query.passkeyoptions;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyOptions;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;

@Service
public class PasskeyOptionsHandler implements QueryHandler<PasskeyOptionsQuery, PasskeyOptions> {

    private final SecondFactorService service;

    public PasskeyOptionsHandler(SecondFactorService service) { this.service = service; }

    @Override
    public PasskeyOptions handle(PasskeyOptionsQuery query) {
        return service.passkeyOptions(query.username(), query.purpose(), query.proved());
    }
}
