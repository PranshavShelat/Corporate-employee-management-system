package cems;

import cems.models.Role;
import cems.security.CemsUser;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LoginTest extends IntegrationTest {

    private MockHttpSession signIn(String username, String password) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(username).password(password)).andExpect(authenticated()).andReturn().getRequest().getSession();
    }

    @Test
    void eachRoleSignsInToItsOwnDashboard() throws Exception {
        mvc.perform(get("/").session(signIn("ada", PASSWORD))).andExpect(view().name("admin/dashboard"));
        mvc.perform(get("/").session(signIn("vikram", PASSWORD))).andExpect(view().name("team/dashboard"));
        mvc.perform(get("/").session(signIn("ASHA", PASSWORD))).andExpect(view().name("me/dashboard"));
    }

    @Test
    void fiveFailuresLockAUsernameForFifteenMinutesWhetherOrNotItExists() throws Exception {
        java.time.Instant start = java.time.Instant.parse("2026-12-23T10:00:00Z");
        loginAttempts.setClock(java.time.Clock.fixed(start, java.time.ZoneOffset.UTC));
        for (String name : List.of("asha", "nobody")) {
            for (int i = 0; i < 4; i++) mvc.perform(formLogin().user(name).password("wrong-" + i)).andExpect(redirectedUrl("/login?error"));
            mvc.perform(formLogin().user(name.toUpperCase() + " ").password("wrong-5")).andExpect(redirectedUrl("/login?error"));
            // Now even the right password is refused, the same way for a real and an invented username.
            mvc.perform(formLogin().user(name).password(PASSWORD)).andExpect(unauthenticated()).andExpect(redirectedUrl("/login?locked"));
        }
        mvc.perform(get("/login").param("locked", "")).andExpect(content().string(containsString("role=\"alert\">Too many failed sign-ins for that username.")));
        // Other usernames are unaffected.
        mvc.perform(formLogin().user("rohan").password(PASSWORD)).andExpect(authenticated());

        loginAttempts.setClock(java.time.Clock.fixed(start.plus(java.time.Duration.ofMinutes(14)), java.time.ZoneOffset.UTC));
        mvc.perform(formLogin().user("asha").password(PASSWORD)).andExpect(redirectedUrl("/login?locked"));
        loginAttempts.setClock(java.time.Clock.fixed(start.plus(java.time.Duration.ofMinutes(15)), java.time.ZoneOffset.UTC));
        mvc.perform(formLogin().user("asha").password(PASSWORD)).andExpect(authenticated());
    }

    @Test
    void failuresSpreadOverMoreThanFifteenMinutesOrClearedBySigningInDontLock() throws Exception {
        java.time.Instant start = java.time.Instant.parse("2026-12-23T10:00:00Z");
        for (int i = 0; i < 8; i++) {
            loginAttempts.setClock(java.time.Clock.fixed(start.plus(java.time.Duration.ofMinutes(4L * i)), java.time.ZoneOffset.UTC));
            mvc.perform(formLogin().user("asha").password("wrong")).andExpect(redirectedUrl("/login?error"));
        }
        for (int i = 0; i < 4; i++) mvc.perform(formLogin().user("rohan").password("wrong")).andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin().user("rohan").password(PASSWORD)).andExpect(authenticated());
        for (int i = 0; i < 4; i++) mvc.perform(formLogin().user("rohan").password("wrong")).andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin().user("rohan").password(PASSWORD)).andExpect(authenticated());
    }

    @Test
    void wrongPasswordUnknownUserAndTheOldDefaultAdminAreRefusedAlike() throws Exception {
        for (String[] c : new String[][]{{"asha", "wrong"}, {"nobody", PASSWORD}, {"admin", "admin"}, {"asha", ""}}) {
            mvc.perform(formLogin().user(c[0]).password(c[1])).andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        }
    }

    @Test
    void aFailedSignInKeepsTheUsernameButNeverThePassword() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/login").session(session).with(csrf()).param("username", " asha ").param("password", "secret-typo"))
            .andExpect(redirectedUrl("/login?error"));
        mvc.perform(get("/login").param("error", "").session(session))
            .andExpect(content().string(containsString("value=\"asha\"")))
            .andExpect(content().string(not(containsString("secret-typo"))));
        mvc.perform(get("/login").param("error", "").session(session))
            .andExpect(content().string(not(containsString("value=\"asha\""))));
    }

    @Test
    void theHashItselfIsNotAPassword() throws Exception {
        mvc.perform(formLogin().user("asha").password(asha.getPasswordHash())).andExpect(unauthenticated());
    }

    @Test
    void anAccountWithoutAPasswordCannotSignIn() throws Exception {
        asha.setPasswordHash(null);
        employees.save(asha);
        mvc.perform(formLogin().user("asha").password("")).andExpect(unauthenticated());
        mvc.perform(formLogin().user("asha").password("null")).andExpect(unauthenticated());
    }

    @Test
    void theHashNeverReachesTheSession() throws Exception {
        SecurityContext context = (SecurityContext) signIn("asha", PASSWORD).getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(((CemsUser) context.getAuthentication().getPrincipal()).getPassword()).isNull();
        assertThat(context.getAuthentication().getCredentials()).isNull();
    }

    @Test
    void theSessionIdChangesOnSignIn() throws Exception {
        MockHttpSession before = new MockHttpSession();
        String id = before.getId();
        mvc.perform(post("/login").session(before).param("username", "asha").param("password", PASSWORD).with(csrf())).andExpect(authenticated());
        assertThat(before.getId()).isNotEqualTo(id);
    }

    @Test
    void signOutNeedsAPostWithAToken() throws Exception {
        MockHttpSession session = signIn("asha", PASSWORD);
        mvc.perform(get("/logout").session(session)).andExpect(status().isNotFound()); // no page answers a GET
        mvc.perform(post("/logout").session(session)).andExpect(redirectedUrl("/login?expired")); // refused: still signed in below
        mvc.perform(get("/").session(session)).andExpect(status().isOk());
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/login?signedout"));
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void changesWithoutACsrfTokenAreRefused() throws Exception {
        // No token at all reads as a form left open past the session, so the answer is the sign-in page. Nothing runs.
        mvc.perform(post("/login").param("username", "asha").param("password", PASSWORD)).andExpect(unauthenticated()).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(post("/admin/departments").param("name", "X").param("location", "Y").with(as(admin))).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(post("/admin/departments").param("name", "X").param("location", "Y").with(as(admin)).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        mvc.perform(post("/me/attendance/clock-in").with(as(asha))).andExpect(redirectedUrl("/login?expired"));
        assertThat(departments.count()).isEqualTo(2);
        assertThat(attendance.count()).isZero();
    }

    @Test
    void everyFormCarriesAToken() throws Exception {
        String html = mvc.perform(get("/admin/people/" + asha.getId()).with(as(admin))).andReturn().getResponse().getContentAsString();
        assertThat(html.split("<form").length).isGreaterThan(5);
        assertThat(html.split("name=\"_csrf\"").length).isEqualTo(html.split("<form").length);
    }

    @Test
    void sharedUsernamesFromOldDataAreRefusedUntilRenamed() throws Exception {
        jdbc.execute("alter table users drop constraint uk_users_username");
        try {
            jdbc.update("update users set username = 'asha' where id = ?", rohan.getId());
            mvc.perform(formLogin().user("asha").password(PASSWORD)).andExpect(unauthenticated());
            mvc.perform(post("/admin/people/" + rohan.getId()).param("name", "Rohan Das").param("username", "rohan").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
            mvc.perform(formLogin().user("asha").password(PASSWORD)).andExpect(authenticated());
        } finally {
            jdbc.execute("alter table users add constraint uk_users_username unique (username)");
        }
    }

    @Test
    void resettingAPasswordOrDeletingAnAccountEndsItsSessions() throws Exception {
        MockHttpSession session = signIn("asha", PASSWORD);
        mvc.perform(post("/admin/people/" + asha.getId() + "/password").param("newPassword", "another-pass").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(formLogin().user("asha").password(PASSWORD)).andExpect(unauthenticated());

        MockHttpSession second = signIn("asha", "another-pass");
        mvc.perform(post("/admin/people/" + asha.getId() + "/delete").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        mvc.perform(get("/").session(second)).andExpect(redirectedUrl("/login?expired"));
    }

    @Test
    void peopleCanChangeTheirOwnPassword() throws Exception {
        MockHttpSession here = signIn("asha", PASSWORD), elsewhere = signIn("asha", PASSWORD);
        mvc.perform(post("/account/password").session(here).with(csrf()).param("currentPassword", "wrong").param("newPassword", "brand-new-pass").param("confirmPassword", "brand-new-pass"))
                .andExpect(status().isUnprocessableEntity()).andExpect(content().string(containsString("current password.")));
        mvc.perform(post("/account/password").session(here).with(csrf()).param("currentPassword", PASSWORD).param("newPassword", "brand-new-pass").param("confirmPassword", "brand-new-pass"))
                .andExpect(redirectedUrl("/account/password"));
        mvc.perform(get("/").session(here)).andExpect(status().isOk());
        mvc.perform(get("/").session(elsewhere)).andExpect(redirectedUrl("/login?expired"));
        signIn("asha", "brand-new-pass");
    }

    @Test
    void theLengthLimitIsInBytesAndSaysSo() throws Exception {
        String fortyAccented = "\u00e9".repeat(40); // 40 characters, 80 bytes
        mvc.perform(post("/account/password").with(csrf()).with(as(asha)).param("currentPassword", PASSWORD).param("newPassword", fortyAccented).param("confirmPassword", fortyAccented))
                .andExpect(status().isUnprocessableEntity()).andExpect(content().string(containsString("Use at most 72 bytes")));
        String thirtyAccented = "\u00e9".repeat(30); // 60 bytes
        mvc.perform(post("/account/password").with(csrf()).with(as(asha)).param("currentPassword", PASSWORD).param("newPassword", thirtyAccented).param("confirmPassword", thirtyAccented))
                .andExpect(redirectedUrl("/account/password"));
    }

    @Test
    void aFormTooLargeForTheServerSaysSo() throws Exception {
        // Tomcat drops the fields of a form over 2 MB, the CSRF token with them.
        MockHttpSession session = signIn("asha", PASSWORD);
        mvc.perform(get("/account/password").session(session)).andExpect(status().isOk());
        mvc.perform(post("/account/password").session(session).contentType("application/x-www-form-urlencoded").content(new byte[3 * 1024 * 1024]))
                .andExpect(status().isPayloadTooLarge());
        mvc.perform(post("/account/password").session(session).param("currentPassword", PASSWORD)).andExpect(status().isForbidden());
    }

    @Test
    void responsesCarrySecurityHeaders() throws Exception {
        mvc.perform(get("/login")).andExpect(header().string("Content-Security-Policy", containsString("script-src 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff")).andExpect(header().string("X-Frame-Options", "DENY"));
    }

    @Test
    void theRoleComesFromTheAccountTypeOnly() {
        assertThat(new CemsUser(asha).getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(new CemsUser(vikram).getAuthorities()).extracting(Object::toString).containsExactly("ROLE_MANAGER");
    }
}
