package com.alex.unijourneybackend.infrastructure.web.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class CorrelationIdFilterTest {

    private static final String OTEL_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    @Test
    void usesTheTraceIdOfTheCurrentSpan() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/anything");
        var response = new MockHttpServletResponse();
        var seenInMdc = new AtomicReference<String>();

        filterWith(tracerWithCurrentTraceId(OTEL_TRACE_ID)).doFilter(request, response, chainRecording(seenInMdc));

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(OTEL_TRACE_ID);
        assertThat(CorrelationIdFilter.currentTraceId(request)).isEqualTo(OTEL_TRACE_ID);
        assertThat(seenInMdc.get()).isEqualTo(OTEL_TRACE_ID);
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void ignoresAFreeFormRequestIdFromTheClient() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/anything");
        request.addHeader(CorrelationIdFilter.HEADER, "client-chosen-id-0001");
        var response = new MockHttpServletResponse();

        filterWith(tracerWithCurrentTraceId(OTEL_TRACE_ID)).doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(OTEL_TRACE_ID);
    }

    @Test
    void withoutASpanGeneratesAnIdOfTheSameShape() throws Exception {
        var response = new MockHttpServletResponse();

        new CorrelationIdFilter().doFilter(new MockHttpServletRequest(), response, new MockFilterChain());

        // what Alloy's log regex and Tempo expect: 32 lowercase hex characters
        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).matches("[0-9a-f]{32}");
    }

    @Test
    void theErrorDispatchKeepsTheIdOfTheOriginalRequest() throws Exception {
        var request = new MockHttpServletRequest("GET", "/error");
        request.setAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE, OTEL_TRACE_ID);
        var response = new MockHttpServletResponse();

        filterWith(tracerWithCurrentTraceId("00000000000000000000000000000001"))
            .doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(OTEL_TRACE_ID);
    }

    private static CorrelationIdFilter filterWith(Tracer tracer) {
        @SuppressWarnings("unchecked")
        ObjectProvider<Tracer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(tracer);
        return new CorrelationIdFilter(provider);
    }

    private static Tracer tracerWithCurrentTraceId(String traceId) {
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext context = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(context);
        when(context.traceId()).thenReturn(traceId);
        return tracer;
    }

    private static MockFilterChain chainRecording(AtomicReference<String> seenInMdc) {
        return new MockFilterChain(new HttpServlet() {
            @Override
            protected void service(HttpServletRequest req, HttpServletResponse resp) {
                seenInMdc.set(MDC.get(CorrelationIdFilter.MDC_KEY));
            }
        });
    }
}
