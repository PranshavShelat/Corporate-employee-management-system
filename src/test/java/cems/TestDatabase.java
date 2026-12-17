package cems;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.util.UUID;

/**
 * The only database the tests can reach: in memory, with a fixed H2 address. Defining the DataSource as a bean
 * switches off Spring Boot's own, so SPRING_DATASOURCE_* variables on a developer's machine have no effect.
 */
@TestConfiguration
public class TestDatabase {
    @Bean
    @Primary
    DataSource testDataSource() {
        return new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;NON_KEYWORDS=MONTH,USER;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000", "sa", "");
    }
}
