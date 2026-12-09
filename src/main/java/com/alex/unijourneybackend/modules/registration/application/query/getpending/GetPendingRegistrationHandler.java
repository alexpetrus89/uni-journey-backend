package com.alex.unijourneybackend.modules.registration.application.query.getpending;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.registration.application.InvalidActivationLinkException;
import com.alex.unijourneybackend.modules.registration.application.port.out.PendingRegistrationRepositoryPort;
import com.alex.unijourneybackend.modules.registration.domain.model.PendingRegistration;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;

@Service
public class GetPendingRegistrationHandler implements QueryHandler<GetPendingRegistrationQuery, RegistrationData> {

    private final PendingRegistrationRepositoryPort port;
    private final Clock clock;

    public GetPendingRegistrationHandler(PendingRegistrationRepositoryPort port, Clock clock) {
        this.port = port;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationData handle(GetPendingRegistrationQuery query) {
        if (query.token() == null || query.token().isBlank()) throw new InvalidActivationLinkException();
        return port.findByTokenHash(OneTimeTokens.hash(query.token()))
            .filter(pending -> !pending.isExpired(clock.instant()))
            .map(PendingRegistration::data)
            .orElseThrow(InvalidActivationLinkException::new);
    }
}
