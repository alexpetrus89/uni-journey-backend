package com.alex.unijourneybackend.infrastructure.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.bus.command.CustomCommandBus;
import com.alex.unijourneybackend.common.application.bus.command.ValidatingCommandBus;
import com.alex.unijourneybackend.infrastructure.metrics.MeteredCommandBus;

import io.micrometer.core.instrument.MeterRegistry;

import jakarta.validation.Validator;

/**
 * Assembla la catena di decorator del CommandBus. L'ordine e' quello di attraversamento:
 * il decorator piu' esterno riceve il comando per primo.
 *
 * <pre>
 *   controller -> MeteredCommandBus -> ValidatingCommandBus -> CustomCommandBus -> handler (@Transactional, @Retryable)
 * </pre>
 *
 * Per aggiungere un comportamento trasversale basta avvolgere un livello in piu' qui, ad esempio
 * {@code new LoggingCommandBus(new ValidatingCommandBus(dispatching, validator))}.
 * Esiste un solo bean {@link CommandBus}: i controller continuano a iniettare l'interfaccia.
 */
@Configuration
public class CommandBusConfiguration {

    @Bean
    CommandBus commandBus(List<CommandHandler<?, ?>> handlers, Validator validator, MeterRegistry meterRegistry) {
        CommandBus dispatching = new CustomCommandBus(handlers);
        // metrics outermost: invalid commands are counted too (error=VALIDATION_FAILED)
        return new MeteredCommandBus(new ValidatingCommandBus(dispatching, validator), meterRegistry);
    }


}
