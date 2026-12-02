package com.alex.unijourneybackend.common.application.bus.command;

import java.util.Objects;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

/**
 * Decorator di {@link CommandBus}: valida il comando con Bean Validation e, solo se e' valido,
 * lo passa al bus decorato. Le annotazioni sui record Command ({@code @NotBlank}, {@code @Pattern},
 * vincoli di classe come {@code @PasswordMatches}) diventano cosi' contratti effettivi
 * dell'application layer, indipendenti dal controller che ha costruito il comando.
 *
 * <p>Gira prima dell'handler, quindi fuori dalla sua transazione: un comando non valido non apre
 * transazioni e non viene ritentato da {@code @Retryable}. In caso di violazioni lancia
 * {@link ConstraintViolationException}, che {@code GlobalExceptionHandler} traduce in
 * 400 con gli errori per campo.
 *
 * <p>Non conosce l'implementazione che decora: altri decorator (logging, metriche, ...) si
 * impilano in {@code CommandBusConfiguration} senza toccare questa classe ne' {@link CustomCommandBus}.
 */
public final class ValidatingCommandBus implements CommandBus {

    private final CommandBus delegate;
    private final Validator validator;

    public ValidatingCommandBus(CommandBus delegate, Validator validator) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
    }

    @Override
    public <R> R dispatch(Command<R> command) {
        Objects.requireNonNull(command, "command must not be null");

        Set<ConstraintViolation<Command<R>>> violations = validator.validate(command);
        if (!violations.isEmpty())
            throw new ConstraintViolationException(
                "Invalid command " + command.getClass().getSimpleName(), violations);

        return delegate.dispatch(command);
    }


}
