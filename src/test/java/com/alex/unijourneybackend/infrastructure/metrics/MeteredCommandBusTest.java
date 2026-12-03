package com.alex.unijourneybackend.infrastructure.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class MeteredCommandBusTest {

    record BookSomething(String what) implements Command<String> {}

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    private long count(String outcome, String error) {
        var timer = registry.find(MeteredCommandBus.METRIC)
            .tags("command", "BookSomething", "outcome", outcome, "error", error).timer();
        return timer == null ? 0 : timer.count();
    }

    @Test
    void countsSuccessfulCommands() {
        CommandBus inner = new CommandBus() {
            @Override
            @SuppressWarnings("unchecked")
            public <R> R dispatch(Command<R> command) { return (R) "ok"; }
        };
        CommandBus bus = new MeteredCommandBus(inner, registry);

        assertThat(bus.dispatch(new BookSomething("exam"))).isEqualTo("ok");
        bus.dispatch(new BookSomething("exam"));

        assertThat(count("success", "none")).isEqualTo(2);
    }

    @Test
    void countsRefusalsByErrorCodeAndRethrows() {
        CommandBus inner = new CommandBus() {
            @Override
            public <R> R dispatch(Command<R> command) { throw new StateConflictException("no"); }
        };
        CommandBus bus = new MeteredCommandBus(inner, registry);

        assertThatThrownBy(() -> bus.dispatch(new BookSomething("exam"))).isInstanceOf(StateConflictException.class);

        assertThat(count("failure", "STATE_CONFLICT")).isEqualTo(1);
        assertThat(count("success", "none")).isZero();
    }

    @Test
    void unknownExceptionsAreTaggedWithTheirClass() {
        assertThat(MeteredCommandBus.errorOf(new IllegalStateException("x"))).isEqualTo("IllegalStateException");
    }
}
