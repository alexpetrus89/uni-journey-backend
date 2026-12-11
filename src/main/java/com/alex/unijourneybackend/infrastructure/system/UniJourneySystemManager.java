package com.alex.unijourneybackend.infrastructure.system;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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
 * Under {@code start.ps1} / {@code mvnw spring-boot:run} nothing restarts it.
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

    @Autowired
    public UniJourneySystemManager(ConfigurableApplicationContext context) {
        this(context, System::exit);
    }

    UniJourneySystemManager(ConfigurableApplicationContext context, ProcessExit exit) {
        this.context = context;
        this.exit = exit;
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
            exit.exit(code);
        });
    }

    /** {@link System#exit}, replaceable in tests. */
    @FunctionalInterface
    interface ProcessExit {
        void exit(int status);
    }


}
