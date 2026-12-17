package cems.security;

import cems.models.Role;
import cems.models.User;
import cems.patterns.UserFactory;
import cems.repositories.AdministratorRepo;
import cems.repositories.UserRepo;
import cems.services.Usernames;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first administrator from CEMS_ADMIN_USERNAME and CEMS_ADMIN_PASSWORD. There is no default account.
 * Once an administrator exists the variables are ignored, so a restart never resets a changed password.
 */
@Component
@Order(2)
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final AdministratorRepo administrators;
    private final UserRepo users;
    private final UserFactory userFactory;
    private final PasswordEncoder encoder;

    @Value("${cems.admin.username:}") private String username;
    @Value("${cems.admin.password:}") private String password;
    @Value("${cems.admin.name:Administrator}") private String name;

    @Override
    public void run(ApplicationArguments args) {
        createFirstAdmin(username, password, name);
    }

    /** Returns true if an administrator was created. */
    public boolean createFirstAdmin(String username, String password, String name) {
        if (administrators.count() > 0) return false;
        String problem = problemWith(username, password);
        if (problem != null) {
            log.error("No administrator account exists and none was created: {} "
                    + "Set CEMS_ADMIN_USERNAME and CEMS_ADMIN_PASSWORD, then restart.", problem);
            return false;
        }
        User admin = userFactory.createUser(Role.ADMIN);
        admin.setUsername(username.trim());
        admin.setName(name.isBlank() ? "Administrator" : name.trim());
        admin.setPasswordHash(encoder.encode(password));
        users.save(admin);
        log.info("Created the first administrator account from the environment. CEMS_ADMIN_PASSWORD can now be removed.");
        return true;
    }

    private String problemWith(String username, String password) {
        if (username.isBlank() || password.isBlank()) return "the variables are not set.";
        if (!Usernames.isValid(username.trim())) return "CEMS_ADMIN_USERNAME is invalid (" + Usernames.RULE + ").";
        String weak = PasswordPolicy.problem(password, PasswordPolicy.ADMIN_MIN_LENGTH);
        if (weak != null) return "CEMS_ADMIN_PASSWORD was refused (" + weak + ")";
        if (!users.findAllByUsernameIgnoreCase(username.trim()).isEmpty()) return "CEMS_ADMIN_USERNAME is already used by an employee account.";
        return null;
    }
}
