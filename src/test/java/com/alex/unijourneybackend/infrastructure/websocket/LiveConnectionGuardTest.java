package com.alex.unijourneybackend.infrastructure.websocket;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.session.MapSession;
import org.springframework.session.SessionRepository;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

class LiveConnectionGuardTest {

    @SuppressWarnings("unchecked")
    private final SessionRepository<MapSession> sessions = mock(SessionRepository.class);
    private final LiveConnectionGuard guard = new LiveConnectionGuard(sessions);
    private final WebSocketHandler handler = guard.track(mock(WebSocketHandler.class));

    @Test
    void closesOnlyTheConnectionsWhoseSessionIsGone() throws Exception {
        when(sessions.findById("alive")).thenReturn(new MapSession("alive"));
        WebSocketSession signedIn = connect("1", Map.of(HttpSessionHandshakeInterceptor.HTTP_SESSION_ID_ATTR_NAME, "alive"));
        WebSocketSession signedOut = connect("2", Map.of(HttpSessionHandshakeInterceptor.HTTP_SESSION_ID_ATTR_NAME, "ended"));
        WebSocketSession withoutSession = connect("3", Map.of());

        guard.closeWithoutSession();
        guard.closeWithoutSession();

        verify(signedIn, never()).close(any());
        verify(signedOut, times(1)).close(CloseStatus.POLICY_VIOLATION);
        verify(withoutSession, times(1)).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void forgetsAConnectionTheBrowserClosed() throws Exception {
        WebSocketSession connection = connect("1", Map.of());
        handler.afterConnectionClosed(connection, CloseStatus.NORMAL);

        guard.closeWithoutSession();

        verify(connection, never()).close(any());
    }

    /** Not knowing is not a reason to disconnect everybody. */
    @Test
    void closesNothingWhileTheSessionsCannotBeRead() throws Exception {
        when(sessions.findById("alive")).thenThrow(new QueryTimeoutException("Redis down"));
        WebSocketSession connection = connect("1", Map.of(HttpSessionHandshakeInterceptor.HTTP_SESSION_ID_ATTR_NAME, "alive"));

        guard.closeWithoutSession();

        verify(connection, never()).close(any());
    }

    private WebSocketSession connect(String id, Map<String, Object> attributes) throws Exception {
        WebSocketSession connection = mock(WebSocketSession.class);
        when(connection.getId()).thenReturn(id);
        when(connection.getAttributes()).thenReturn(attributes);
        handler.afterConnectionEstablished(connection);
        return connection;
    }
}
