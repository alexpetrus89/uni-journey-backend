package com.alex.unijourneybackend.infrastructure.system;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.infrastructure.websocket.WebSocketBrokerStatus;
import com.alex.unijourneybackend.infrastructure.websocket.WebSocketBrokerStatusService;

/**
 * Admin-only operations on the running process.
 * <p>
 * POST, not GET: a state-changing GET bypasses CSRF protection, and SameSite=Lax cookies are still
 * sent on top-level GET navigations, so a link clicked by a logged-in admin could stop the server.
 */
@RestController
@RequestMapping("/api/v1/system")
public class UniJourneySystemController {

    private final WebSocketBrokerStatusService webSocketBroker;

    public UniJourneySystemController(WebSocketBrokerStatusService webSocketBroker) {
        this.webSocketBroker = webSocketBroker;
    }

    /** State of the WebSocket (STOMP) broker, for the admin "Message broker" page. */
    @GetMapping("/websocket")
    public ResponseEntity<WebSocketBrokerStatus> webSocketBroker() {
        return ResponseEntity.ok(webSocketBroker.status());
    }

    /**
     * Gate for the monitoring tools (Grafana, Prometheus, Alloy) behind nginx {@code auth_request}:
     * reaching this method means the session acts as ADMIN (see paths-by-role-mappings.json),
     * otherwise Spring Security answers 401/403 and nginx refuses the request.
     * The username goes back to Grafana through its auth proxy (single sign-on).
     */
    @GetMapping("/observability/authorize")
    public ResponseEntity<Void> authorizeObservability(Authentication authentication) {
        return ResponseEntity.noContent().header("X-Auth-User", authentication.getName()).build();
    }

    @PostMapping("/restart")
    public ResponseEntity<String> restartApp() {
        UniJourneySystemManager.restartWithScript();
        return ResponseEntity.accepted().body("Restart triggered. Check logs for progress.");
    }

    @PostMapping("/shutdown")
    public ResponseEntity<String> shutdownApp() {
        UniJourneySystemManager.shutdown();
        return ResponseEntity.accepted().body("Shutdown triggered. Application will exit.");
    }


}
