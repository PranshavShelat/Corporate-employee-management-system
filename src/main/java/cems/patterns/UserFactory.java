package cems.patterns;

import cems.models.*;
import org.springframework.stereotype.Component;

@Component
public class UserFactory {
    // FACTORY PATTERN: the only place that decides which User subtype a role means.
    public User createUser(Role role) {
        return switch (role) {
            case EMPLOYEE -> new Employee();
            case MANAGER -> new Manager();
            case ADMIN -> new Administrator();
        };
    }
}
