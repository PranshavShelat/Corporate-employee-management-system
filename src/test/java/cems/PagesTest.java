package cems;

import cems.models.Employee;
import cems.models.Project;
import cems.models.Role;
import cems.services.LeaveService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** How the pages are written: layout rules in the stylesheet and markup that assistive technology relies on. */
class PagesTest extends IntegrationTest {
    @Autowired LeaveService leaveService;

    String page(String path, RequestPostProcessor who) throws Exception {
        return mvc.perform(get(path).with(who)).andReturn().getResponse().getContentAsString();
    }

    String css() throws Exception {
        return mvc.perform(get("/css/app.css")).andReturn().getResponse().getContentAsString();
    }

    /** The declarations of the first rule with exactly this selector. */
    static String rule(String css, String selector) {
        int at = css.indexOf("\n" + selector + " {");
        assertThat(at).as("rule " + selector).isNotNegative();
        return css.substring(css.indexOf('{', at) + 1, css.indexOf('}', at));
    }

    @Test
    void onlyFreeTextCellsBreakInsideAWord() throws Exception {
        LocalDate start = LocalDate.now().plusMonths(1);
        callAs(asha, () -> { leaveService.apply(asha.getId(), "Physiotherapyappointmentfollowupatthecityhospital", start, start); return null; });
        assertThat(page("/admin/leave", as(admin))).contains("<td data-label=\"Reason\" class=\"text\">Physiotherapyappointmentfollowupatthecityhospital</td>");
        assertThat(page("/me/leave", as(asha))).contains("<td data-label=\"Reason\" class=\"text\">Physiotherapy");

        String css = css();
        assertThat(rule(css, ".table td")).contains("overflow-wrap: break-word").doesNotContain("anywhere");
        assertThat(rule(css, ".table .text")).contains("overflow-wrap: anywhere");
    }

    @Test
    void aLongOneWordProjectTitleBreaksInsteadOfWideningThePage() throws Exception {
        String title = "Quarterlyreconciliationofvendorledgersandpaymentrunsacrossallregionalofficesandsubsidiaries";
        Project long1 = project(title);
        Employee nila = person("Nila Bose", "nila", Role.EMPLOYEE, engineering, long1);
        assertThat(page("/admin/projects", as(admin))).contains("<td data-label=\"Title\" class=\"text\"><a href=\"/admin/projects/" + long1.getId() + "\">" + title);
        assertThat(page("/admin/people", as(admin))).contains("<td data-label=\"Projects\" class=\"text\">" + title);
        assertThat(page("/admin/departments/" + engineering.getId(), as(admin))).contains("<td data-label=\"Projects\" class=\"text\">" + title);
        assertThat(page("/team", as(vikram))).contains("<td data-label=\"Projects\" class=\"text\">" + title);
        assertThat(page("/me/projects", as(nila))).contains("<h2>" + title + "</h2>");
        assertThat(rule(css(), "h2")).contains("overflow-wrap: anywhere");
    }

    @Test
    void selectsLookAndSizeLikeTextInputsInEveryBrowser() throws Exception {
        String css = css();
        assertThat(rule(css, "select")).contains("appearance: none", "-webkit-appearance: none", "linear-gradient");
        assertThat(rule(css, "input:not([type=radio]), select")).contains("min-height: 2.65rem");
        assertThat(rule(css, ":focus-visible, select:focus")).contains("outline: 3px solid var(--accent)");
        // The policy has no img-src, so data: images would be blocked: the arrow must not be one.
        assertThat(css).doesNotContain("url(");
        mvc.perform(get("/login")).andExpect(result ->
                assertThat(result.getResponse().getHeader("Content-Security-Policy")).doesNotContain("img-src").contains("default-src 'self'"));
    }

    /** Every id that an aria-describedby names, that the page doesn't contain. */
    static List<String> brokenReferences(String html) {
        List<String> broken = new ArrayList<>();
        Matcher m = Pattern.compile("aria-describedby=\"([^\"]*)\"").matcher(html);
        while (m.find()) {
            for (String id : m.group(1).trim().split("\\s+")) {
                if (!html.contains("id=\"" + id + "\"")) broken.add(id);
            }
        }
        return broken;
    }

    @Test
    void describedByNamesOnlyWhatIsShown() throws Exception {
        String form = page("/admin/people/new", as(admin));
        assertThat(form).contains("aria-describedby=\"username-hint\"").doesNotContain("-error");
        assertThat(brokenReferences(form)).isEmpty();
        for (String path : List.of("/me/leave", "/account/password")) assertThat(brokenReferences(page(path, as(asha)))).as(path).isEmpty();

        String failed = mvc.perform(post("/admin/payroll").param("employeeId", "").param("basicPay", "lots").with(csrf()).with(as(admin)))
                .andReturn().getResponse().getContentAsString();
        assertThat(failed).contains("aria-describedby=\"employeeId-error\"", "id=\"employeeId-error\"", "aria-describedby=\"basicPay-error\"");
        assertThat(brokenReferences(failed)).isEmpty();
        String people = mvc.perform(post("/admin/people").param("name", "Nila Bose").param("username", "asha").param("password", "first-pass-1").param("role", "EMPLOYEE")
                .with(csrf()).with(as(admin))).andReturn().getResponse().getContentAsString();
        assertThat(people).contains("aria-describedby=\"username-error username-hint\"");
        assertThat(brokenReferences(people)).isEmpty();
    }

    @Test
    void aFailedFormSaysSoAndFocusesItsFirstProblem() throws Exception {
        String people = mvc.perform(post("/admin/people").param("name", "").param("username", "a b").param("password", "short").param("role", "EMPLOYEE")
                .with(csrf()).with(as(admin))).andReturn().getResponse().getContentAsString();
        assertThat(people).contains("role=\"alert\">Check the 3 highlighted fields.</p>");
        assertThat(people.split(" autofocus=", -1)).hasSize(2);
        assertThat(people).containsPattern("<input type=\"text\"[^>]*autofocus[^>]*id=\"name\"");

        String both = mvc.perform(post("/admin/payroll").param("employeeId", "").param("basicPay", "lots").with(csrf()).with(as(admin)))
                .andReturn().getResponse().getContentAsString();
        assertThat(both).contains("role=\"alert\">Check the 2 highlighted fields.</p>").containsPattern("<select[^>]*autofocus[^>]*id=\"employeeId\"");
        assertThat(both.split(" autofocus=", -1)).hasSize(2);

        String fine = page("/admin/people/new", as(admin));
        assertThat(fine).doesNotContain("role=\"alert\"", "autofocus");
    }

    @Test
    void monthsAreEnglishAbbreviationsWhateverTheBrowserLanguage() throws Exception {
        LocalDate september = LocalDate.of(LocalDate.now().getYear() + (LocalDate.now().getMonthValue() >= 9 ? 1 : 0), 9, 14);
        callAs(asha, () -> { leaveService.apply(asha.getId(), "Wedding", september, september); return null; });
        String html = mvc.perform(get("/me/leave").locale(Locale.UK).header("Accept-Language", "en-GB").with(as(asha)))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("14 Sep " + september.getYear()).doesNotContain("Sept");
    }

    @Test
    void clockTimesNameTheServerTimeZone() throws Exception {
        String zone = DateTimeFormatter.ofPattern("zzz", Locale.ENGLISH).format(ZonedDateTime.now());
        assertThat(page("/me/attendance", as(asha))).contains("Times in " + zone);
        assertThat(page("/team", as(vikram))).contains("Times in " + zone + ".");
    }

    @Test
    void deleteConfirmationsHaveACancel() throws Exception {
        for (String path : List.of("/admin/people/" + asha.getId(), "/admin/departments/" + engineering.getId(), "/admin/projects/" + payments.getId())) {
            assertThat(page(path, as(admin))).as(path).contains("<a class=\"btn quiet\" href=\"" + path + "\">Cancel</a>");
        }
    }
}
