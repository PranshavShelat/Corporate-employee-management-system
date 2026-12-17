package cems.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

/** Ends an account's sessions when it is deleted or its password changes. */
@Component
@RequiredArgsConstructor
public class SessionControl {
    private final SessionRegistry registry;

    public void endSessions(Long userId) {
        endSessionsExcept(userId, null);
    }

    public void endSessionsExcept(Long userId, String keepSessionId) {
        registry.getAllPrincipals().stream()
                .filter(p -> p instanceof CemsUser user && user.getId().equals(userId))
                .flatMap(p -> registry.getAllSessions(p, false).stream())
                .filter(s -> !s.getSessionId().equals(keepSessionId))
                .forEach(SessionInformation::expireNow);
    }
}
