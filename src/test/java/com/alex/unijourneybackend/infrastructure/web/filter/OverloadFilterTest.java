package com.alex.unijourneybackend.infrastructure.web.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailResponseWriter;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import tools.jackson.databind.ObjectMapper;

class OverloadFilterTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final CountDownLatch end = new CountDownLatch(1);

    @Test
    void theRequestPastTheLimitIsRefusedAtOnceAndTheOthersGoOn() throws Exception {
        OverloadFilter filter = filter(2, 2);
        CompletableFuture<Integer> first = inProgress(filter, "GET", "/api/v1/study-plan");
        CompletableFuture<Integer> second = inProgress(filter, "GET", "/api/v1/study-plan");
        assertThat(registry.get(OverloadFilter.IN_PROGRESS).gauge().value()).isEqualTo(2);

        MockHttpServletResponse refused = send(filter, "GET", "/api/v1/study-plan");

        assertThat(refused.getStatus()).isEqualTo(503);
        assertThat(refused.getContentType()).startsWith("application/problem+json");
        assertThat(refused.getContentAsString()).contains("SERVICE_UNAVAILABLE");
        // within what the frontend is willing to wait (MAX_RETRY_AFTER_MS, 10 s)
        assertThat(Integer.parseInt(refused.getHeader("Retry-After"))).isBetween(1, 10);
        assertThat(refusals("requests")).isEqualTo(1);

        end.countDown();
        assertThat(first.get(5, TimeUnit.SECONDS)).isEqualTo(200);
        assertThat(second.get(5, TimeUnit.SECONDS)).isEqualTo(200);
        assertThat(send(filter, "GET", "/api/v1/study-plan").getStatus()).isEqualTo(200);
        assertThat(registry.get(OverloadFilter.IN_PROGRESS).gauge().value()).isZero();
    }

    @Test
    void aCrowdAtTheDoorDoesNotStopWhoIsInside() throws Exception {
        OverloadFilter filter = filter(3, 1);
        CompletableFuture<Integer> signIn = inProgress(filter, "POST", OverloadFilter.SIGN_IN_PATH);

        assertThat(send(filter, "POST", OverloadFilter.SIGN_IN_PATH).getStatus()).isEqualTo(503);
        assertThat(refusals("sign-ins")).isEqualTo(1);
        assertThat(send(filter, "GET", "/api/v1/study-plan").getStatus()).isEqualTo(200);

        end.countDown();
        assertThat(signIn.get(5, TimeUnit.SECONDS)).isEqualTo(200);
        assertThat(send(filter, "POST", OverloadFilter.SIGN_IN_PATH).getStatus()).isEqualTo(200);
    }

    /** A place that is never given back would close the backend a little at every error. */
    @Test
    void aRequestThatFailsOrIsRefusedGivesItsPlaceBack() throws Exception {
        OverloadFilter filter = filter(1, 1);
        FilterChain failing = (request, response) -> { throw new ServletException("broken"); };
        for (int i = 0; i < 3; i++)
            assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("POST", OverloadFilter.SIGN_IN_PATH),
                new MockHttpServletResponse(), failing)).hasMessage("broken");

        CompletableFuture<Integer> only = inProgress(filter, "GET", "/api/v1/study-plan");
        // passes the sign-ins' limit, stops at the general one
        assertThat(send(filter, "POST", OverloadFilter.SIGN_IN_PATH).getStatus()).isEqualTo(503);
        end.countDown();
        only.get(5, TimeUnit.SECONDS);
        assertThat(send(filter, "POST", OverloadFilter.SIGN_IN_PATH).getStatus()).isEqualTo(200);
    }

    private OverloadFilter filter(int requests, int signIns) {
        return new OverloadFilter(new OverloadProperties(requests, signIns), new ProblemDetailFactory(Clock.systemUTC()),
            new ProblemDetailResponseWriter(new ObjectMapper()), registry);
    }

    /** A request that has entered and stays inside until {@link #end}. */
    private CompletableFuture<Integer> inProgress(OverloadFilter filter, String method, String path) throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CompletableFuture<Integer> status = CompletableFuture.supplyAsync(() -> {
            try {
                MockHttpServletResponse response = new MockHttpServletResponse();
                filter.doFilter(new MockHttpServletRequest(method, path), response, (req, res) -> {
                    entered.countDown();
                    await(end);
                });
                return response.getStatus();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        await(entered);
        return status;
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static MockHttpServletResponse send(OverloadFilter filter, String method, String path) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest(method, path), response, new MockFilterChain());
        return response;
    }

    private double refusals(String limit) {
        return registry.get(OverloadFilter.REFUSED).tag("limit", limit).counter().count();
    }
}
