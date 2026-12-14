package com.alex.unijourneybackend.infrastructure.system;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.infrastructure.system.application.RestartApplicationCommand;
import com.alex.unijourneybackend.infrastructure.system.application.ShutdownApplicationCommand;
import com.alex.unijourneybackend.infrastructure.websocket.WebSocketBrokerStatus;
import com.alex.unijourneybackend.infrastructure.websocket.WebSocketBrokerStatusService;

/**
 * Admin-only operations on the running process.
 * <p>
 * POST, not GET: a state-changing GET bypasses CSRF protection, and SameSite=Lax cookies are still
 * sent on top-level GET navigations, so a link clicked by a logged-in admin could stop the server.
 * Restart and shutdown also ask for the 6-digit system PIN ({@link SystemControlPin}).
 */
@RestController
@RequestMapping("/api/v1/system")
public class UniJourneySystemController {

    private final WebSocketBrokerStatusService webSocketBroker;
    private final CommandBus commandBus;

    public UniJourneySystemController(WebSocketBrokerStatusService webSocketBroker, CommandBus commandBus) {
        this.webSocketBroker = webSocketBroker;
        this.commandBus = commandBus;
    }

    /** State of the WebSocket (STOMP) broker, for the admin "Message broker" page. */
    @GetMapping("/websocket")
    public ResponseEntity<WebSocketBrokerStatus> webSocketBroker() {
        return ResponseEntity.ok(webSocketBroker.status());
    }

    /**
     * Gate for the monitoring tools (Grafana, Prometheus, Alloy) behind nginx {@code auth_request}:
     * reaching this method means the session acts as an ADMIN with the MONITORING permission
     * (AdminAreaAuthorizationManager), otherwise Spring Security answers 401/403 and nginx refuses the request.
     * The username goes back to Grafana through its auth proxy (single sign-on).
     */
    @GetMapping("/observability/authorize")
    public ResponseEntity<Void> authorizeObservability(Authentication authentication) {
        return ResponseEntity.noContent().header("X-Auth-User", authentication.getName()).build();
    }

    /**
     * Gate for the Vault UI behind nginx {@code auth_request} ({@code /vault/}, {@code /ui/},
     * {@code /v1/}): the super admin's only (AdminAreaAuthorizationManager). Vault still asks for
     * its own login afterwards: this only decides who may see the login page.
     */
    @GetMapping("/vault/authorize")
    public ResponseEntity<Void> authorizeVault() {
        return ResponseEntity.noContent().build();
    }

    /**
     * Stops this instance with an exit code that asks its supervisor (Docker restart policy) to
     * start it again; see {@link UniJourneySystemManager}.
     */
    @PostMapping("/restart")
    public ResponseEntity<String> restartApp(@RequestBody SystemControlRequest request) {
        commandBus.dispatch(new RestartApplicationCommand(request.pin()));
        return ResponseEntity.accepted().body("Restart triggered: the instance stops and its supervisor starts it again.");
    }

    @PostMapping("/shutdown")
    public ResponseEntity<String> shutdownApp(@RequestBody SystemControlRequest request) {
        commandBus.dispatch(new ShutdownApplicationCommand(request.pin()));
        return ResponseEntity.accepted().body("Shutdown triggered. Application will exit.");
    }

    /** Body of restart and shutdown: the system PIN (checked by the handler, never logged). */
    public record SystemControlRequest(String pin) {

        @Override
        public String toString() {
            return "SystemControlRequest[pin=******]";
        }
    }
}
