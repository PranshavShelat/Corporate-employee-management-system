package cems.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.session.HttpSessionEventPublisher;

/**
 * Deny by default. URLs are matched to roles here; the services repeat the check with @PreAuthorize
 * and narrow it to the caller's own department or records.
 * CSRF protection, session-id change on sign-in and POST-only sign-out are Spring Security defaults, left on.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Session attribute holding the username of the last failed sign-in, read once by the sign-in page. */
    public static final String LAST_USERNAME = "cems.lastUsername";
    /** The areas that need a particular role. */
    static final String ADMIN_AREA = "/admin/**", TEAM_AREA = "/team/**", OWN_AREA = "/me/**";

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SessionRegistry sessions, RefusalHandler refusals) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                .requestMatchers("/login", "/css/**", "/favicon.svg", "/error").permitAll()
                .requestMatchers(ADMIN_AREA).hasRole("ADMIN")
                .requestMatchers(TEAM_AREA).hasRole("MANAGER")
                .requestMatchers(OWN_AREA).hasAnyRole("EMPLOYEE", "MANAGER")
                .requestMatchers("/", "/account/**").authenticated()
                .anyRequest().denyAll())
            .exceptionHandling(errors -> errors.accessDeniedHandler(refusals))
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .failureHandler((request, response, e) -> {
                    // Keep the typed username for the next page view so it can be shown again. Never the password.
                    String typed = request.getParameter("username");
                    if (typed != null) request.getSession().setAttribute(LAST_USERNAME, typed.strip().substring(0, Math.min(typed.strip().length(), 100)));
                    response.sendRedirect(request.getContextPath() + "/login?error");
                }))
            .logout(logout -> logout
                .logoutSuccessUrl("/login?signedout")
                .deleteCookies("JSESSIONID"))
            .sessionManagement(session -> session
                .invalidSessionUrl("/login?expired")
                .maximumSessions(-1)
                .sessionRegistry(sessions)
                .expiredUrl("/login?expired"))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; script-src 'none'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'"))
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }
}
