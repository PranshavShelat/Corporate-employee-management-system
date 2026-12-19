package cems;

import cems.models.Role;
import cems.models.User;
import cems.security.AdminBootstrap;
import cems.security.DepartmentNameIndex;
import cems.security.LegacyPasswordUpgrade;
import cems.security.UsernameIndex;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;

/** What happens at startup: the password upgrade, the first administrator and the username and department name indexes. */
@ExtendWith(OutputCaptureExtension.class)
class AccountSetupTest extends IntegrationTest {
    @Autowired LegacyPasswordUpgrade upgrade;
    @Autowired AdminBootstrap bootstrap;
    @Autowired UsernameIndex usernameIndex;
    @Autowired DepartmentNameIndex departmentIndex;

    @Nested
    class PasswordUpgrade {
        @BeforeEach
        void makeItAnOldDatabase() {
            jdbc.execute("alter table users add column password varchar(255)");
            jdbc.execute("alter table users add column role varchar(255)");
            jdbc.update("update users set password_hash = null, password = 'plain-' || username");
        }

        @AfterEach
        void backToNew() {
            jdbc.execute("alter table users drop column password");
            jdbc.execute("alter table users drop column role");
        }

        @Test
        void hashesEveryPlainTextPasswordAndClearsIt(CapturedOutput log) throws Exception {
            assertThat(upgrade.upgrade()).isEqualTo(5);
            assertThat(jdbc.queryForObject("select count(*) from users where password is not null", Integer.class)).isZero();
            assertThat(jdbc.queryForList("select password_hash from users", String.class)).hasSize(5)
                    .allMatch(h -> h.startsWith("$2a$") && h.length() == 60).doesNotHaveDuplicates();
            mvc.perform(formLogin().user("asha").password("plain-asha")).andExpect(authenticated().withRoles("EMPLOYEE"));
            mvc.perform(formLogin().user("vikram").password("plain-vikram")).andExpect(authenticated().withRoles("MANAGER"));
            assertThat(log.getAll()).contains("5 existing account(s)").doesNotContain("plain-asha");
        }

        @Test
        void nobodyCanSignInWithAPlainTextRowBeforeTheUpgrade() throws Exception {
            mvc.perform(formLogin().user("asha").password("plain-asha")).andExpect(unauthenticated());
        }

        @Test
        void runningItAgainChangesNothing() {
            upgrade.upgrade();
            var before = jdbc.queryForList("select password_hash from users order by id", String.class);
            assertThat(upgrade.upgrade()).isZero();
            assertThat(jdbc.queryForList("select password_hash from users order by id", String.class)).isEqualTo(before);
        }

        @Test
        void aPlainTextPasswordThatLooksLikeAHashIsStillHashed() throws Exception {
            String lookalike = encoder.encode("known-to-attacker");
            jdbc.update("update users set password = ? where id = ?", lookalike, asha.getId());
            upgrade.upgrade();
            mvc.perform(formLogin().user("asha").password("known-to-attacker")).andExpect(unauthenticated());
            mvc.perform(formLogin().user("asha").password(lookalike)).andExpect(authenticated());
        }

        @Test
        void blankPasswordsLockTheAccountAndAnExistingHashIsKept(CapturedOutput log) throws Exception {
            String hash = encoder.encode("already-changed");
            jdbc.update("update users set password = ' ' where id = ?", asha.getId());
            jdbc.update("update users set password_hash = ? where id = ?", hash, rohan.getId());
            upgrade.upgrade();
            mvc.perform(formLogin().user("asha").password(" ")).andExpect(unauthenticated());
            mvc.perform(formLogin().user("rohan").password("already-changed")).andExpect(authenticated());
            assertThat(log.getAll()).contains("1 account(s) had a blank password");
        }

        /** The old version stored any role a request sent. The account type decides now, so this grants nothing. */
        @Test
        void anAdminRoleLeftInTheOldColumnGrantsNothing() throws Exception {
            jdbc.update("update users set role = 'ADMIN' where id = ?", asha.getId());
            upgrade.upgrade();
            mvc.perform(formLogin().user("asha").password("plain-asha")).andExpect(authenticated().withRoles("EMPLOYEE"));
        }
    }

    @Nested
    class FirstAdministrator {
        @BeforeEach
        void noAdministrator() {
            administrators.deleteAll();
        }

        @Test
        void isCreatedFromTheEnvironmentValues(CapturedOutput log) throws Exception {
            assertThat(bootstrap.createFirstAdmin("root.admin", "a-long-passphrase", "Kavya Raman")).isTrue();
            User created = users.findAllByUsernameIgnoreCase("root.admin").get(0);
            assertThat(created.getRole()).isEqualTo(Role.ADMIN);
            assertThat(created.getPasswordHash()).startsWith("$2a$");
            mvc.perform(formLogin().user("root.admin").password("a-long-passphrase")).andExpect(authenticated().withRoles("ADMIN"));
            assertThat(log.getAll()).doesNotContain("a-long-passphrase");
        }

        @Test
        void isNotCreatedWithoutValuesAndTheLogSaysWhy(CapturedOutput log) {
            assertThat(bootstrap.createFirstAdmin("", "", "Administrator")).isFalse();
            assertThat(administrators.count()).isZero();
            assertThat(log.getAll()).contains("CEMS_ADMIN_USERNAME and CEMS_ADMIN_PASSWORD");
        }

        @Test
        void refusesAWeakPasswordAndATakenUsername() {
            assertThat(bootstrap.createFirstAdmin("root.admin", "admin", "A")).isFalse();
            assertThat(bootstrap.createFirstAdmin("Asha", "a-long-passphrase", "A")).isFalse();
            assertThat(administrators.count()).isZero();
        }

        @Test
        void isLeftAloneOnceOneExists() throws Exception {
            bootstrap.createFirstAdmin("root.admin", "a-long-passphrase", "A");
            assertThat(bootstrap.createFirstAdmin("root.admin", "a-different-passphrase", "A")).isFalse();
            assertThat(bootstrap.createFirstAdmin("second", "a-different-passphrase", "A")).isFalse();
            assertThat(administrators.count()).isEqualTo(1);
            mvc.perform(formLogin().user("root.admin").password("a-long-passphrase")).andExpect(authenticated());
        }
    }

    @Test
    void theUsernameIndexWaitsForDuplicatesToBeRenamed() {
        assertThat(usernameIndex.ensure()).isTrue();
        jdbc.execute("alter table users drop constraint uk_users_username");
        jdbc.update("update users set username = 'asha' where id = ?", rohan.getId());
        assertThat(usernameIndex.ensure()).isFalse();
        jdbc.update("update users set username = 'rohan' where id = ?", rohan.getId());
        assertThat(usernameIndex.ensure()).isTrue();
        jdbc.execute("drop index uk_users_username"); // back to how Hibernate makes it
        jdbc.execute("alter table users add constraint uk_users_username unique (username)");
    }

    @Test
    void theDepartmentNameIndexWaitsForDuplicatesToBeRemoved(CapturedOutput log) {
        assertThat(departmentIndex.ensure()).isTrue();
        jdbc.execute("alter table department drop constraint uk_department_name");
        jdbc.update("update department set dept_name = 'Engineering' where id = ?", design.getId());
        assertThat(departmentIndex.ensure()).isFalse();
        assertThat(log).contains("1 department name(s) are used by more than one department");
        assertThat(departments.count()).isEqualTo(2);
        jdbc.update("update department set dept_name = 'Design' where id = ?", design.getId());
        assertThat(departmentIndex.ensure()).isTrue();
        jdbc.execute("drop index uk_department_name"); // back to how Hibernate makes it
        jdbc.execute("alter table department add constraint uk_department_name unique (dept_name)");
    }
}
