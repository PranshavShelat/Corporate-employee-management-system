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
 * Makes department names unique in databases created before they had to be, the same way {@link UsernameIndex} does
 * for usernames. The index compares names with the column's collation, and so does the duplicate check here; on MySQL's
 * default utf8mb4_0900_ai_ci that ignores case and accents, as the check in DepartmentService does. If duplicates exist
 * nothing is changed: the log names how many, and the index is added at the next start once an administrator has
 * deleted all but one of each.
 */
@Component
@Order(4)
@RequiredArgsConstructor
public class DepartmentNameIndex implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DepartmentNameIndex.class);
    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        ensure();
    }

    /** Returns true if department names are unique in the database afterwards. */
    public boolean ensure() {
        if (exists()) return true;
        List<String> shared = jdbc.queryForList("select dept_name from department where dept_name is not null group by dept_name having count(*) > 1", String.class);
        if (!shared.isEmpty()) {
            log.warn("{} department name(s) are used by more than one department. New departments are still checked, but two added "
                    + "at the same moment could share a name until an administrator deletes all but one of each and the app restarts.", shared.size());
            return false;
        }
        jdbc.execute("create unique index uk_department_name on department (dept_name)");
        log.info("Added the unique index on department names.");
        return true;
    }

    private boolean exists() {
        return Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) c -> {
            DatabaseMetaData meta = c.getMetaData();
            String table = meta.storesUpperCaseIdentifiers() ? "DEPARTMENT" : "department";
            try (ResultSet rs = meta.getIndexInfo(c.getCatalog(), c.getSchema(), table, true, false)) {
                while (rs.next()) if ("dept_name".equalsIgnoreCase(rs.getString("COLUMN_NAME"))) return true;
            }
            return false;
        }));
    }
}
