package com.alex.unijourneybackend.common.application.bus.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;

class ValidatingCommandBusTest {

    record Greet(@NotBlank String name) implements Command<String> {}

    private static ValidatorFactory factory;

    @BeforeAll
    static void init() { factory = Validation.buildDefaultValidatorFactory(); }

    @AfterAll
    static void close() { factory.close(); }

    private final AtomicInteger dispatched = new AtomicInteger();

    private final CommandBus delegate = new CommandBus() {
        @Override
        @SuppressWarnings("unchecked")
        public <R> R dispatch(Command<R> command) {
            dispatched.incrementAndGet();
            return (R) ("hello " + ((Greet) command).name());
        }
    };

    @Test
    void validCommandReachesDelegate() {
        CommandBus bus = new ValidatingCommandBus(delegate, factory.getValidator());

        assertThat(bus.dispatch(new Greet("Alex"))).isEqualTo("hello Alex");
        assertThat(dispatched).hasValue(1);
    }

    @Test
    void invalidCommandIsRejectedBeforeDelegate() {
        CommandBus bus = new ValidatingCommandBus(delegate, factory.getValidator());

        assertThatThrownBy(() -> bus.dispatch(new Greet(" ")))
            .isInstanceOf(ConstraintViolationException.class)
            .satisfies(ex -> assertThat(((ConstraintViolationException) ex).getConstraintViolations())
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("name"));
        assertThat(dispatched).hasValue(0);
    }
}
