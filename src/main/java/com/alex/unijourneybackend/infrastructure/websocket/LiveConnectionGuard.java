package com.alex.unijourneybackend.infrastructure.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

/**
 * Ends the live connection of who is no longer signed in.
 *
 * <p>A WebSocket is checked once, when it opens; after that it is a pipe of its own, on which no request
 * passes through the security filters again. So every {@code app.websocket.session-check} each open
 * connection of this instance is compared with the HTTP session it was opened with
 * (complete mediation: a permission is checked again, not remembered): session gone, for whatever
 * reason (sign-out, expiry, account closed, password reset), connection closed. Looking at the sessions
 * instead of listening for their end covers every reason, on whatever instance it happened.
 *
 * <p>Closed with 1008 (policy violation). A session that only changed its id (sign-in, role switch) is
 * closed too: the browser reconnects with the new one. While Redis does not answer, nothing is closed.
 */
@Configuration
public class LiveConnectionGuard implements WebSocketMessageBrokerConfigurer {

    private static final Logger log = LoggerFactory.getLogger(LiveConnectionGuard.class);

    private final SessionRepository<? extends Session> sessions;
    private final Map<String, WebSocketSession> open = new ConcurrentHashMap<>();

    public LiveConnectionGuard(SessionRepository<? extends Session> sessions) {
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.addDecoratorFactory(this::track);
    }

    WebSocketHandler track(WebSocketHandler handler) {
        return new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession connection) throws Exception {
                open.put(connection.getId(), connection);
                super.afterConnectionEstablished(connection);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession connection, CloseStatus status) throws Exception {
                open.remove(connection.getId());
                super.afterConnectionClosed(connection, status);
            }
        };
    }

    @Scheduled(fixedDelayString = "${app.websocket.session-check:30s}")
    void closeWithoutSession() {
        try {
            for (WebSocketSession connection : open.values())
                if (!signedIn(connection)) close(connection);
        } catch (DataAccessException e) {
            log.warn("Live connections not checked, the sessions cannot be read: {}", e.getMessage());
        }
    }

    private boolean signedIn(WebSocketSession connection) {
        Object id = connection.getAttributes().get(HttpSessionHandshakeInterceptor.HTTP_SESSION_ID_ATTR_NAME);
        return id instanceof String sessionId && sessions.findById(sessionId) != null;
    }

    private void close(WebSocketSession connection) {
        open.remove(connection.getId());
        try {
            connection.close(CloseStatus.POLICY_VIOLATION);
        } catch (IOException e) {
            log.debug("Live connection already gone: {}", e.getMessage());
        }
    }
}
