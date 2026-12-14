package com.alex.unijourneybackend.infrastructure.system;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Stops this backend instance on request of an administrator.
 * <p>
 * The process is stopped on a thread of its own, a moment after the request: stopping the
 * application from the request thread would make the graceful shutdown wait for that very request
 * (and the client would never get its answer).
 * <p>
 * The application does not restart itself: relaunching Maven or a JVM from inside the process
 * fails in a container (no Maven, no sources) and leaves an orphan process elsewhere. A restart
 * stops the process with {@link #RESTART_EXIT_CODE}, and the supervisor starts it again: Docker's
 * {@code restart: unless-stopped} (docker/backend/compose.yaml) or any other process manager.
 * <p>
 * {@code start.ps1} is such a supervisor too, but it can't see the exit code: {@code mvnw
 * spring-boot:run} turns any non-zero code into a plain failure. So when {@code app.system.restart-marker}
 * names a file (start.ps1 sets {@code APP_RESTART_MARKER}), a restart writes it before exiting, and
 * the script starts Spring Boot again when it finds it. Elsewhere (container, plain mvnw) it is empty.
 */
@Component
public class UniJourneySystemManager {

    /** EX_TEMPFAIL (sysexits.h): "try again", i.e. start the process again. */
    public static final int RESTART_EXIT_CODE = 75;
    public static final int SHUTDOWN_EXIT_CODE = 0;

    static final Duration DELAY = Duration.ofMillis(500);

    private static final Logger logger = LoggerFactory.getLogger(UniJourneySystemManager.class);

    private final ConfigurableApplicationContext context;
    private final ProcessExit exit;
    /** File that tells start.ps1 to start Spring Boot again; null when nobody waits for it. */
    private final Path restartMarker;

    @Autowired
    public UniJourneySystemManager(
        ConfigurableApplicationContext context,
        @Value("${app.system.restart-marker:}") String restartMarker
    ) {
        this(context, restartMarker, System::exit);
    }

    UniJourneySystemManager(ConfigurableApplicationContext context, ProcessExit exit) {
        this(context, "", exit);
    }

    UniJourneySystemManager(ConfigurableApplicationContext context, String restartMarker, ProcessExit exit) {
        this.context = context;
        this.exit = exit;
        this.restartMarker = restartMarker == null || restartMarker.isBlank() ? null : Path.of(restartMarker);
    }

    /** Stops the process; the supervisor is expected to start it again. */
    public void restart() {
        logger.warn("Restart requested: stopping with exit code {} so that the supervisor starts the backend again", RESTART_EXIT_CODE);
        stopLater(RESTART_EXIT_CODE);
    }

    /** Stops the process. */
    public void shutdown() {
        logger.warn("Shutdown requested: stopping the backend");
        stopLater(SHUTDOWN_EXIT_CODE);
    }

    private void stopLater(int exitCode) {
        Thread.ofPlatform().name("unijourney-stop").daemon(false).start(() -> {
            try {
                Thread.sleep(DELAY);
            } catch (InterruptedException _) {
                Thread.currentThread().interrupt();
            }
            int code = SpringApplication.exit(context, () -> exitCode);
            logger.info("Application context closed, exit code {}", code);
            if (code == RESTART_EXIT_CODE) markRestart();
            exit.exit(code);
        });
    }

    private void markRestart() {
        if (restartMarker == null) return;
        try {
            Path dir = restartMarker.toAbsolutePath().getParent();
            if (dir != null) Files.createDirectories(dir);
            Files.writeString(restartMarker, Instant.now().toString());
            logger.info("Restart marker written: {}", restartMarker);
        } catch (IOException e) {
            logger.warn("Restart marker {} could not be written: nobody will start the backend again", restartMarker, e);
        }
    }

    /** {@link System#exit}, replaceable in tests. */
    @FunctionalInterface
    interface ProcessExit {
        void exit(int status);
    }


}
