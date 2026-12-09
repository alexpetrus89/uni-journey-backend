package com.alex.unijourneybackend.infrastructure.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;

/** The process stops on its own thread, after the request, with the exit code of the operation. */
class UniJourneySystemManagerTest {

    private final ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);

    @Test
    void restartStopsWithTheCodeThatAsksTheSupervisorToStartItAgain() throws Exception {
        CompletableFuture<Integer> exited = new CompletableFuture<>();
        new UniJourneySystemManager(context, exited::complete).restart();

        assertThat(exited).isNotDone();   // the caller returns first: the request gets its answer
        assertThat(exited.get(5, TimeUnit.SECONDS)).isEqualTo(UniJourneySystemManager.RESTART_EXIT_CODE);
    }

    @Test
    void shutdownStopsWithExitCodeZero() throws Exception {
        CompletableFuture<Integer> exited = new CompletableFuture<>();
        new UniJourneySystemManager(context, exited::complete).shutdown();

        assertThat(exited.get(5, TimeUnit.SECONDS)).isZero();
    }
}
