package cems;

import cems.services.LeaveService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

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
}
