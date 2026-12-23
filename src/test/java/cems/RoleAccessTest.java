package cems;

import cems.models.User;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.*;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Every endpoint against every role, with who may use it written out here by hand. */
class RoleAccessTest extends IntegrationTest {
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    /** A = administrator, M = manager, E = employee. */
    private static final Map<String, String> ALLOWED = new LinkedHashMap<>();
    static {
        ALLOWED.put("GET /", "AME");
        ALLOWED.put("GET /account/password", "AME");
        ALLOWED.put("POST /account/password", "AME");
        for (String e : List.of("GET /admin/people", "GET /admin/people/new", "POST /admin/people", "GET /admin/people/{id}",
                "POST /admin/people/{id}", "POST /admin/people/{id}/password", "GET /admin/people/{id}/password", "POST /admin/people/{id}/projects", "GET /admin/people/{id}/projects",
                "POST /admin/people/{id}/projects/{projectId}/remove", "POST /admin/people/{id}/delete",
                "GET /admin/departments", "POST /admin/departments", "GET /admin/departments/{id}", "POST /admin/departments/{id}/delete",
                "GET /admin/projects", "POST /admin/projects", "GET /admin/projects/{id}", "POST /admin/projects/{id}/rename", "GET /admin/projects/{id}/rename",
                "POST /admin/projects/{id}/clone", "POST /admin/projects/{id}/delete",
                "GET /admin/leave", "POST /admin/leave/{id}/decision", "GET /admin/attendance", "POST /admin/attendance/{id}/close", "GET /admin/attendance/{id}/close", "GET /admin/payroll", "POST /admin/payroll")) ALLOWED.put(e, "A");
        for (String e : List.of("GET /me/projects", "POST /me/projects/{id}/progress", "GET /me/projects/{id}/progress", "GET /me/leave", "POST /me/leave", "POST /me/leave/{id}/cancel", "GET /me/attendance",
                "POST /me/attendance/clock-in", "POST /me/attendance/clock-out", "POST /me/attendance/close-open", "GET /me/attendance/close-open", "GET /me/payslips")) ALLOWED.put(e, "ME");
        ALLOWED.put("GET /team", "M");
        ALLOWED.put("GET /team/{id}", "M");
    }

    /** Fails when someone adds an endpoint without deciding who may use it. */
    @Test
    void everyEndpointIsListed() {
        Set<String> actual = new TreeSet<>();
        mappings.getHandlerMethods().forEach((info, method) -> {
            if (!method.getBeanType().getPackageName().startsWith("cems")) return;
            info.getMethodsCondition().getMethods().forEach(m -> info.getPatternValues().forEach(p -> actual.add(m + " " + p)));
        });
        actual.remove("GET /login");
        assertThat(actual).isEqualTo(new TreeSet<>(ALLOWED.keySet()));
    }

    @TestFactory
    Stream<DynamicTest> rolesAreEnforcedOnEveryEndpoint() {
        return ALLOWED.entrySet().stream().flatMap(entry -> Stream.of("A", "M", "E", "nobody").map(who ->
                dynamicTest(entry.getKey() + " as " + who, () -> {
                    fill();
                    String[] parts = entry.getKey().split(" ");
                    User u = switch (who) { case "A" -> admin; case "M" -> vikram; case "E" -> asha; default -> null; };
                    String path = parts[1].replace("{projectId}", "" + payments.getId()).replace("{id}", "" + idFor(parts[1], u));
                    var req = request(HttpMethod.valueOf(parts[0]), path).with(csrf());
                    if (u == null) {
                        mvc.perform(req).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
                    } else {
                        int code = mvc.perform(req.with(as(u))).andReturn().getResponse().getStatus();
                        if (entry.getValue().contains(who)) assertThat(code).isNotIn(401, 403, 404, 405, 500);
                        else assertThat(code).isEqualTo(403);
                    }
                })));
    }

    private Long idFor(String path, User u) {
        if (path.contains("departments")) return engineering.getId();
        if (path.startsWith("/me/leave")) {
            cems.models.Employee owner = u instanceof cems.models.Employee e ? e : asha; // their own request
            return leaves.save(owner.createLeaveRequest("Trip", java.time.LocalDate.now(), java.time.LocalDate.now())).getId();
        }
        if (path.contains("leave")) return leaves.save(asha.createLeaveRequest("Trip", java.time.LocalDate.now(), java.time.LocalDate.now())).getId();
        if (path.contains("me/projects")) return payments.getId();
        if (path.startsWith("/admin/attendance")) return openShift(asha, java.time.LocalDate.now().minusDays(1)).getRecordId();
        if (path.startsWith("/admin/projects")) return payments.getId();
        return asha.getId();
    }

    @Test
    void anAddressWithNoPageIsNotFoundForSomeoneSignedIn() throws Exception {
        for (User u : List.of(admin, vikram, asha)) {
            mvc.perform(request(HttpMethod.GET, "/something-new").with(as(u))).andExpect(status().isNotFound());
        }
        mvc.perform(request(HttpMethod.GET, "/something-new")).andExpect(redirectedUrlPattern("**/login"));
        // Inside an area someone lacks the role for, every address is refused alike, so none is revealed.
        mvc.perform(request(HttpMethod.GET, "/admin/no-such-page").with(as(asha))).andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.GET, "/admin/people").with(as(asha))).andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.GET, "/admin/no-such-page").with(as(admin))).andExpect(status().isNotFound());
    }

    @Test
    void anIdThatIsNotANumberIsNotFound() throws Exception {
        for (String path : List.of("/admin/people/abc", "/admin/projects/abc", "/admin/departments/abc", "/admin/people/1x/password")) {
            mvc.perform(request(HttpMethod.GET, path).with(as(admin))).andExpect(status().isNotFound());
        }
        mvc.perform(request(HttpMethod.GET, "/team/members").with(as(vikram))).andExpect(status().isNotFound());
        mvc.perform(request(HttpMethod.POST, "/admin/projects/abc/rename").param("title", "X").with(csrf()).with(as(admin))).andExpect(status().isNotFound());
        // A bad value in a field is still a bad request, not a missing page.
        mvc.perform(request(HttpMethod.POST, "/admin/leave/1/decision").param("decision", "MAYBE").with(csrf()).with(as(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aPageWithoutAnAccessRuleIsDeniedEvenToAnAdministrator() throws Exception {
        RequestMappingInfo unlisted = RequestMappingInfo.paths("/something-new").methods(RequestMethod.GET).options(mappings.getBuilderConfiguration()).build();
        mappings.registerMapping(unlisted, new Probe(), Probe.class.getMethod("open"));
        try {
            mvc.perform(request(HttpMethod.GET, "/something-new").with(as(admin))).andExpect(status().isForbidden());
            mvc.perform(request(HttpMethod.POST, "/something-new").with(csrf()).with(as(admin))).andExpect(status().isForbidden());
        } finally {
            mappings.unregisterMapping(unlisted);
        }
    }

    static class Probe {
        @ResponseBody
        public String open() {
            return "open";
        }
    }

    @Test
    void oldUnprotectedEndpointsAreGone() throws Exception {
        for (String old : List.of("/add-user", "/delete-user", "/update-leave", "/generate-salary", "/delete-department")) {
            mvc.perform(request(HttpMethod.POST, old).with(csrf())).andExpect(status().is3xxRedirection());
            mvc.perform(request(HttpMethod.POST, old).with(csrf()).with(as(asha))).andExpect(status().isNotFound());
        }
    }
}
