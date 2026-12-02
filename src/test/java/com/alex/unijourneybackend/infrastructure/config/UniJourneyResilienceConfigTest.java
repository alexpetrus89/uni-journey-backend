package com.alex.unijourneybackend.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.resilience.annotation.Retryable;

import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;

/** Verifies that the resilience configuration actually turns @Retryable on, with the project's convention. */
class UniJourneyResilienceConfigTest {

    public static class FlakyService {
        // the bean is a CGLIB proxy: read the counter through a method, a field read would hit the proxy
        private final AtomicInteger calls = new AtomicInteger();

        public int calls() {
            return calls.get();
        }

        @Retryable(includes = DataAccessServiceException.class, maxRetries = 2, delay = 0)
        public String failTwiceThenSucceed() {
            if (calls.incrementAndGet() <= 2) throw new DataAccessServiceException("db down");
            return "ok";
        }

        @Retryable(includes = DataAccessServiceException.class, maxRetries = 2, delay = 0)
        public void alwaysFail() {
            calls.incrementAndGet();
            throw new DataAccessServiceException("db down");
        }

        @Retryable(includes = DataAccessServiceException.class, maxRetries = 2, delay = 0)
        public void concurrentUpdate() {
            calls.incrementAndGet();
            throw new ConcurrentUpdateException(new IllegalStateException("stale version"));
        }
    }

    private AnnotationConfigApplicationContext context;
    private FlakyService service;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        context.register(UniJourneyResilienceConfig.class, FlakyService.class);
        context.refresh();
        service = context.getBean(FlakyService.class);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void transientPersistenceFailuresAreRetried() {
        assertThat(service.failTwiceThenSucceed()).isEqualTo("ok");
        assertThat(service.calls()).isEqualTo(3);
    }

    @Test
    void lastFailureIsPropagatedWhenRetriesAreExhausted() {
        assertThatThrownBy(service::alwaysFail).isInstanceOf(DataAccessServiceException.class);
        assertThat(service.calls()).isEqualTo(3);
    }

    @Test
    void optimisticLockConflictsAreNotRetried() {
        assertThatThrownBy(service::concurrentUpdate).isInstanceOf(ConcurrentUpdateException.class);
        assertThat(service.calls()).isEqualTo(1);
    }
}
