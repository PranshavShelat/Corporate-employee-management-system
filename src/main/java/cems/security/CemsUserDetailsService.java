package cems.security;

import cems.models.User;
import cems.repositories.UserRepo;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CemsUserDetailsService implements UserDetailsService {
    private static final Logger log = LoggerFactory.getLogger(CemsUserDetailsService.class);
    private final UserRepo users;

    @Override
    public UserDetails loadUserByUsername(String username) {
        List<User> matches = users.findAllByUsernameIgnoreCase(username.trim());
        if (matches.size() > 1) {
            log.warn("Sign-in refused: accounts {} share one username. An administrator must rename all but one.",
                    matches.stream().map(User::getId).toList());
        }
        if (matches.size() != 1) throw new UsernameNotFoundException("No single account with that username");
        return new CemsUser(matches.get(0));
    }
}
