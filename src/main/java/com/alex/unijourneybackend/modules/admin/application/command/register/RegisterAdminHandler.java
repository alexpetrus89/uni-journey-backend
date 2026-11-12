package com.alex.unijourneybackend.modules.admin.application.command.register;

import java.util.Objects;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.admin.application.factory.AdminFactory;
import com.alex.unijourneybackend.modules.admin.application.port.out.AdminRepositoryPort;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.service.AdminCodeGenerator;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractRegistrationApplicationService;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.factory.RegistrationResponseFactory;

@Service
public class RegisterAdminHandler
    extends AbstractRegistrationApplicationService
    implements CommandHandler<RegisterAdminCommand, RegistrationResponse> {

    private static final int MAX_ADMIN_CODE_GENERATION_ATTEMPTS = 5;

    private final AdminRepositoryPort port;
    private final AdminFactory factory;
    private final AdminCodeGenerator generator;

    public RegisterAdminHandler(
        AdminRepositoryPort port,
        AdminFactory factory,
        AdminCodeGenerator generator,
        PendingDomainEventsPublisher publisher,
        RegistrationResponseFactory responseFactory
    ) {
        super(publisher, responseFactory);
        this.port = port;
        this.factory = factory;
        this.generator = generator;
    }


    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(
        retryFor = DataAccessServiceException.class,
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000)
    )
    public RegistrationResponse handle(RegisterAdminCommand command) {

        // 1. generazione codice admin univoco
        AdminCode code = generateUniqueAdminCode();

        // 2. creazione entità in memoria — nessun accesso al DB, fuori dal wrapper
        Admin admin = factory.create(command, code);

        Objects.requireNonNull(admin, "Admin cannot be null");

        // 3. persistenza
        Admin savedAdmin = port.create(admin);

        // 4. pubblicazione eventi
        publishPendingDomainEvents(savedAdmin);

        // 5. costruzione response
        return buildRegistrationResponse(savedAdmin, savedAdmin.getAdminCode().value());
    }


    private AdminCode generateUniqueAdminCode() {
        for (int attempt = 0; attempt < MAX_ADMIN_CODE_GENERATION_ATTEMPTS; attempt++) {
            AdminCode candidate = generator.generate();
            Objects.requireNonNull(candidate, "Generated admin code cannot be null");

            if (!port.existsByAdminCode(candidate)) return candidate;
        }

        throw new DataAccessServiceException("Unable to generate a unique admin code after multiple attempts.");
    }


}
