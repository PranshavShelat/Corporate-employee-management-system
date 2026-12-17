package cems.services;

import cems.models.Role;
import cems.models.User;
import cems.repositories.UserRepo;
import cems.security.PasswordPolicy;
import cems.security.SessionControl;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What anyone signed in can do to their own account. */
@Service
@RequiredArgsConstructor
@Transactional
@PreAuthorize("isAuthenticated()")
public class AccountService {
    private final UserRepo users;
    private final PasswordEncoder encoder;
    private final SessionControl sessions;

    /** Changes the password and signs the account out everywhere except the current session. */
    @PreAuthorize("#userId == authentication.principal.id")
    public void changePassword(Long userId, String current, String next, String confirm, String currentSessionId) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Account"));
        if (current == null || current.isEmpty() || user.getPasswordHash() == null || !encoder.matches(current, user.getPasswordHash())) {
            throw new RuleViolation("currentPassword", "That isn't your current password.");
        }
        int min = user.getRole() == Role.ADMIN ? PasswordPolicy.ADMIN_MIN_LENGTH : PasswordPolicy.MIN_LENGTH;
        String weak = PasswordPolicy.problem(next, min);
        if (weak != null) throw new RuleViolation("newPassword", weak);
        if (!next.equals(confirm)) throw new RuleViolation("confirmPassword", "The two passwords don't match.");
        user.setPasswordHash(encoder.encode(next));
        sessions.endSessionsExcept(userId, currentSessionId);
    }
}
