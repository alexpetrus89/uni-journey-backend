package com.alex.unijourneybackend.modules.registration.application.command.activate;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.registration.application.InvalidActivationLinkException;
import com.alex.unijourneybackend.modules.registration.application.port.out.PendingRegistrationRepositoryPort;
import com.alex.unijourneybackend.modules.registration.domain.model.PendingRegistration;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;

/**
 * Creates the account of a confirmed registration and forgets the request, in one transaction: if
 * the creation fails (e-mail or tax code taken meanwhile, password refused, invitation no longer
 * valid) the request and its link stay valid.
 */
@Service
public class ActivateRegistrationHandler implements CommandHandler<ActivateRegistrationCommand, RegistrationResult> {

    private static final Logger log = LoggerFactory.getLogger(ActivateRegistrationHandler.class);

    private final PendingRegistrationRepositoryPort port;
    /** Lazy: the bus is built from every handler, this one included. */
    private final ObjectProvider<CommandBus> commandBus;
    private final Clock clock;

    public ActivateRegistrationHandler(PendingRegistrationRepositoryPort port, ObjectProvider<CommandBus> commandBus, Clock clock) {
        this.port = port;
        this.commandBus = commandBus;
        this.clock = clock;
    }

    @Override
    @Transactional
    public RegistrationResult handle(ActivateRegistrationCommand command) {
        PendingRegistration pending = port
            .findByTokenHashForUpdate(OneTimeTokens.hash(command.token()))
            .filter(found -> !found.isExpired(clock.instant()))
            .orElseThrow(InvalidActivationLinkException::new);

        RegistrationResult result = commandBus.getObject().dispatch(command.registration());
        if (!pending.data().username().equals(result.username()))
            throw new IllegalStateException("The activated registration does not match the pending request");

        port.deleteByUsername(pending.data().username());
        log.info("Registration confirmed: role={}", pending.data().role());
        return result;
    }
}
