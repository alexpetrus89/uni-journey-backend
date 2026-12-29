package com.alex.unijourneybackend.modules.auth.infrastructure.security.session;

import java.time.Duration;
import java.util.Objects;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.alex.unijourneybackend.common.application.port.out.AccountSessionsPort;

import jakarta.servlet.http.HttpSession;

/**
 * Which HTTP sessions (Spring Session, Redis) belong to which account, so that they can be ended
 * from another request: an admin removing a profile or closing the account, a password reset.
 * <p>
 * The default Spring Session repository keeps no index by principal (the indexed one needs Redis
 * keyspace notifications, CONFIG and pub/sub, which the backend's ACL user may not use), so the
 * session ids are recorded here at sign-in, at every change of the session id and on
 * {@code GET /auth/me}, in one Redis set per account under {@code unijourney:}. Ids of sessions
 * that already expired are harmless: deleting them does nothing.
 * <p>
 * Redis errors are logged and swallowed: a sign-in must not fail because the index could not be
 * written.
 */
@Component
public class RedisAccountSessionRegistry implements AccountSessionsPort {

    static final String KEY_PREFIX = "unijourney:account-sessions:";

    /** Longer than any session lives without a request ({@code /auth/me} refreshes it). */
    static final Duration INDEX_TTL = Duration.ofDays(7);

    private static final Logger log = LoggerFactory.getLogger(RedisAccountSessionRegistry.class);

    private final StringRedisTemplate redis;
    private final SessionRepository<? extends Session> sessions;

    public RedisAccountSessionRegistry(StringRedisTemplate redis, SessionRepository<? extends Session> sessions) {
        this.redis = redis;
        this.sessions = sessions;
    }

    /** Records that {@code sessionId} is a session of {@code username}. */
    public void register(String username, String sessionId) {
        if (username == null || sessionId == null) return;
        String key = key(username);
        try {
            redis.opsForSet().add(key, sessionId);
            redis.expire(key, INDEX_TTL);
        } catch (DataAccessException e) {
            log.warn("Could not record the session of {} for revocation: {}", username, e.getMessage());
        }
    }

    @Override
    public void endAllSessions(String username) {
        Objects.requireNonNull(username, "username must not be null");
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    endNow(username);
                }
            });
        } else {
            endNow(username);
        }
    }

    private void endNow(String username) {
        String key = key(username);
        try {
            Set<String> ids = redis.opsForSet().members(key);
            if (ids != null) {
                ids.forEach(sessions::deleteById);
                endCurrentRequestSession(ids);
            }
            redis.delete(key);
            log.info("Ended {} session(s) of {}", ids == null ? 0 : ids.size(), username);
        } catch (DataAccessException e) {
            log.error("Could not end the sessions of {}: they stay valid until they expire", username, e);
        }
    }

    /**
     * The request being served may belong to one of the sessions just deleted (the holder changes their own
     * password). Spring Session would write it back at the end, find it gone and answer 500 for something
     * that was done: invalidated here, it is not written.
     */
    private static void endCurrentRequestSession(Set<String> ended) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) return;
        HttpSession session = attributes.getRequest().getSession(false);
        if (session != null && ended.contains(session.getId())) session.invalidate();
    }

    private static String key(String username) {
        return KEY_PREFIX + username;
    }
}
