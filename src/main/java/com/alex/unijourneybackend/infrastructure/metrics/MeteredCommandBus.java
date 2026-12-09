package com.alex.unijourneybackend.infrastructure.metrics;

import java.util.Objects;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.validation.ConstraintViolationException;

/**
 * Outermost {@link CommandBus} decorator: every use case becomes a business metric.
 *
 * <p>Timer {@code unijourney.commands} (Prometheus: {@code unijourney_commands_seconds_*}) with tags
 * {@code command} (record simple name, e.g. {@code BookAppealCommand}), {@code outcome}
 * ({@code success} / {@code failure}) and {@code error} (the {@code ErrorCode}, e.g.
 * {@code CONFLICT_OF_INTEREST}, {@code VALIDATION_FAILED}, else the exception class; {@code none}
 * on success). So "exams booked", "grades recorded" or "swaps refused for a conflict of interest"
 * are queries, not code in the handlers.
 *
 * <p>Tag values come from a closed set (command classes, error codes), so cardinality stays bounded.
 */
public final class MeteredCommandBus implements CommandBus {

    static final String METRIC = "unijourney.commands";

    private final CommandBus delegate;
    private final MeterRegistry registry;

    public MeteredCommandBus(CommandBus delegate, MeterRegistry registry) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
    }

    @Override
    public <R> R dispatch(Command<R> command) {
        Objects.requireNonNull(command, "command must not be null");
        Timer.Sample sample = Timer.start(registry);
        String error = "none";
        try {
            return delegate.dispatch(command);
        } catch (RuntimeException ex) {
            error = errorOf(ex);
            throw ex;
        } finally {
            sample.stop(Timer
                .builder(METRIC)
                .description("Use cases executed through the command bus")
                .tag("command", command.getClass().getSimpleName())
                .tag("outcome", "none".equals(error) ? "success" : "failure")
                .tag("error", error)
                .publishPercentileHistogram()
                .register(registry));
        }
    }

    static String errorOf(RuntimeException ex) {
        if (ex instanceof UniJourneyException uj && uj.getCode() != null) return uj.getCode().name();
        if (ex instanceof ConstraintViolationException) return "VALIDATION_FAILED";
        return ex.getClass().getSimpleName();
    }


}
