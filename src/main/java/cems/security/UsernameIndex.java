package cems.security;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.List;

/**
 * Makes usernames unique in databases created before they had to be. Hibernate creates the index on new databases
 * but doesn't add it to an existing table. If duplicates exist the index waits: those accounts can't sign in until
 * an administrator renames all but one, and the next start adds it.
 */
@Component
@Order(3)
@RequiredArgsConstructor
public class UsernameIndex implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(UsernameIndex.class);
    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        ensure();
    }

    /** Returns true if usernames are unique in the database afterwards. */
    public boolean ensure() {
        if (exists()) return true;
        List<String> shared = jdbc.queryForList("select lower(username) from users where username is not null group by lower(username) having count(*) > 1", String.class);
        if (!shared.isEmpty()) {
            log.warn("{} username(s) are shared by more than one account. Those accounts can't sign in until an administrator "
                    + "renames all but one of each on the People page.", shared.size());
            return false;
        }
        jdbc.execute("create unique index uk_users_username on users (username)");
        log.info("Added the unique index on usernames.");
        return true;
    }

    private boolean exists() {
        return Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) c -> {
            DatabaseMetaData meta = c.getMetaData();
            String table = meta.storesUpperCaseIdentifiers() ? "USERS" : "users";
            try (ResultSet rs = meta.getIndexInfo(c.getCatalog(), c.getSchema(), table, true, false)) {
                while (rs.next()) if ("username".equalsIgnoreCase(rs.getString("COLUMN_NAME"))) return true;
            }
            return false;
        }));
    }
}
