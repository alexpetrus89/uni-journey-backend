package com.alex.unijourneybackend.infrastructure.web.clienterrors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;

/**
 * Receives errors seen in users' browsers and writes them to the {@code client-errors} log, which
 * Alloy ships to Loki with the backend logs; {@code unijourney_client_errors_total{kind}} counts
 * them for dashboards and alerts.
 * <p>
 * Public (errors happen on the sign-in page too) and rate limited by nginx. Every value is
 * flattened to one line so a crafted report cannot forge extra log lines.
 */
@RestController
@RequestMapping("/api/v1/client-errors")
public class ClientErrorController {

    private static final Logger clientLog = LoggerFactory.getLogger("client-errors");

    private final MeterRegistry registry;

    public ClientErrorController(MeterRegistry registry) {
        this.registry = registry;
    }

    @PostMapping
    public ResponseEntity<Void> report(@Valid @RequestBody ClientErrorReport report, Authentication authentication) {
        registry.counter("unijourney.client.errors", "kind", report.kind()).increment();
        String user = authentication != null && authentication.isAuthenticated() ? authentication.getName() : "anonymous";
        clientLog.warn("Browser {} on {} for {}: {} status={} traceId={} version={} stack={}",
            report.kind(), oneLine(report.url()), oneLine(user), oneLine(report.message()), report.status(),
            oneLine(report.traceId()), oneLine(report.appVersion()), oneLine(report.stack()));
        return ResponseEntity.accepted().build();
    }

    /** Control characters (CR, LF, ...) become spaces: one report, one log line. */
    static String oneLine(String value) {
        return value == null ? "-" : value.replaceAll("\\p{Cntrl}", " ");
    }


}
