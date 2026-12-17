package cems.security;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * One-time upgrade of databases created before passwords were hashed.
 *
 * Old versions kept plain text in users.password. This version never reads that column to sign anyone in: hashes
 * live in users.password_hash. At startup every remaining plain-text value is hashed into the new column and
 * cleared in the same UPDATE, so a crash can't leave a row half done and running it again changes nothing.
 * If it fails, so does startup: the app won't run beside plain-text passwords.
 */
@Component
@Order(1)
@RequiredArgsConstructor
public class LegacyPasswordUpgrade implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(LegacyPasswordUpgrade.class);
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;

    @Override
    public void run(ApplicationArguments args) {
        upgrade();
    }

    /** Returns how many accounts were upgraded. */
    public int upgrade() {
        if (!hasLegacyColumn()) return 0;
        List<Long> ids = jdbc.queryForList("select id from users where password is not null order by id", Long.class);
        int upgraded = 0, blank = 0;
        for (Long id : ids) {
            List<String> found = jdbc.queryForList("select password from users where id = ? and password is not null", String.class, id);
            if (found.isEmpty()) continue; // another instance got here first
            String plain = found.get(0);
            if (plain.isBlank()) {
                jdbc.update("update users set password = null where id = ?", id);
                blank++;
            } else {
                upgraded += jdbc.update("update users set password_hash = coalesce(password_hash, ?), password = null where id = ? and password is not null",
                        encoder.encode(plain), id);
            }
        }
        if (upgraded > 0) log.info("Hashed the plain-text passwords of {} existing account(s) and cleared the old column.", upgraded);
        if (blank > 0) log.warn("{} account(s) had a blank password and can't sign in until an administrator sets one.", blank);
        return upgraded;
    }

    private boolean hasLegacyColumn() {
        ResultSetExtractor<Boolean> check = rs -> {
            for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                if ("password".equalsIgnoreCase(rs.getMetaData().getColumnName(i))) return true;
            }
            return false;
        };
        return Boolean.TRUE.equals(jdbc.query("select * from users where 1 = 0", check));
    }
}
