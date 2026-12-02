package com.alex.unijourneybackend.infrastructure.system;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only operations on the running process.
 * <p>
 * POST, not GET: a state-changing GET bypasses CSRF protection, and SameSite=Lax cookies are still
 * sent on top-level GET navigations, so a link clicked by a logged-in admin could stop the server.
 */
@RestController
@RequestMapping("/api/v1/system")
public class UniJourneySystemController {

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
