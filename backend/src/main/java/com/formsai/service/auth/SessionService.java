package com.formsai.service.auth;

import com.formsai.config.AppProperties;
import com.formsai.model.auth.Session;
import com.formsai.repository.SessionRepository;
import com.formsai.security.CurrentUser;
import com.formsai.security.SecretTokens;
import com.formsai.util.AppClock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class SessionService {

    private final SessionRepository sessions;
    private final AppClock clock;
    private final Duration lifetime;

    public SessionService(SessionRepository sessions, AppClock clock, AppProperties properties) {
        this.sessions = sessions;
        this.clock = clock;
        this.lifetime = properties.sessionLifetime();
    }

    public String start(UUID userId) {
        String token = SecretTokens.generate();
        sessions.insert(Session.start(userId, SecretTokens.digest(token), lifetime, clock.now()));
        return token;
    }

    public Optional<CurrentUser> resolve(String token) {
        Optional<Session> session = find(token);
        if (session.isPresent() && session.get().isExpired(clock.now())) {
            sessions.delete(session.get().id());
            return Optional.empty();
        }
        return session.map(active -> new CurrentUser(active.userId(), active.id()));
    }

    public void end(String token) {
        find(token).ifPresent(session -> sessions.delete(session.id()));
    }

    public void endOtherSessions(CurrentUser user) {
        sessions.deleteOthers(user.id(), user.sessionId());
    }

    private Optional<Session> find(String token) {
        return sessions.findByTokenHash(SecretTokens.digest(token));
    }
}
