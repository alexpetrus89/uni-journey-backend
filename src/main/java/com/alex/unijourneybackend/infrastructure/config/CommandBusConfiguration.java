package com.alex.unijourneybackend.infrastructure.config;

import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.alex.unijourneybackend.common.application.audit.AuditTrail;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.bus.command.CustomCommandBus;
import com.alex.unijourneybackend.common.application.bus.command.ValidatingCommandBus;
import com.alex.unijourneybackend.infrastructure.audit.AuditingCommandBus;
import com.alex.unijourneybackend.infrastructure.audit.MeteredAuditTrail;
import com.alex.unijourneybackend.infrastructure.metrics.MeteredCommandBus;

import jakarta.validation.Validator;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * Assembla la catena di decorator del CommandBus. L'ordine e' quello di attraversamento:
 * il decorator piu' esterno riceve il comando per primo.
 *
 * <pre>
 *   controller -> MeteredCommandBus -> AuditingCommandBus -> ValidatingCommandBus -> CustomCommandBus -> handler (@Transactional, @Retryable)
 * </pre>
 *
 * Per aggiungere un comportamento trasversale basta avvolgere un livello in piu' qui, ad esempio
 * {@code new LoggingCommandBus(new ValidatingCommandBus(dispatching, validator))}.
 * Esiste un solo bean {@link CommandBus}: i controller continuano a iniettare l'interfaccia.
 */
@Configuration
public class CommandBusConfiguration {

    @Bean
    CommandBus commandBus(
        List<CommandHandler<?, ?>> handlers,
        Validator validator,
        MeterRegistry meterRegistry,
        AuditTrail auditTrail
    ) {
        CommandBus dispatching = new CustomCommandBus(handlers);
        // metrics outermost: invalid commands are counted too (error=VALIDATION_FAILED);
        // audit outside validation: a refused attempt is recorded as well
        CommandBus audited = new AuditingCommandBus(new ValidatingCommandBus(dispatching, validator), auditTrail, Clock.systemUTC());
        return new MeteredCommandBus(audited, meterRegistry);
    }

    /** What everybody who injects {@link AuditTrail} gets: the audit module's one, with failed writes counted. */
    @Bean
    @Primary
    AuditTrail meteredAuditTrail(@Qualifier("auditTrailService") AuditTrail auditTrail, MeterRegistry meterRegistry) {
        return new MeteredAuditTrail(auditTrail, meterRegistry);
    }
}
