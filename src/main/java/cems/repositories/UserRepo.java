package cems.repositories;

import cems.models.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserRepo extends JpaRepository<User, Long> {
    /** A list, because data from before usernames were unique may hold duplicates. */
    List<User> findAllByUsernameIgnoreCase(String username);
}
