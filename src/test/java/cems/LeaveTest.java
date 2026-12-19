package cems;

import cems.models.LeaveRequest;
import cems.models.LeaveStatus;
import cems.services.LeaveService;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LeaveTest extends IntegrationTest {
    @Autowired LeaveService service;
    @Autowired cems.services.DashboardService dashboards;
    private final LocalDate start = LocalDate.now().plusMonths(2);

    private Long apply(int days) throws Exception {
        callAs(asha, () -> { service.apply(asha.getId(), "Trip", start, start.plusDays(days - 1)); return null; });
        return leaves.findByEmployee(asha.getId()).get(0).getId();
    }

    private void decide(Long id, String decision) throws Exception {
        mvc.perform(post("/admin/leave/" + id + "/decision").param("decision", decision).with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/leave"));
    }

    private LeaveStatus statusOf(Long id) {
        return leaves.findById(id).orElseThrow().getStatus();
    }

    @Test
    void rejectingTwiceRefundsOnce() throws Exception {
        Long id = apply(5);
        assertThat(balance(asha)).isEqualTo(15);
        decide(id, "REJECTED");
        assertThat(balance(asha)).isEqualTo(20);
        decide(id, "REJECTED");
        decide(id, "REJECTED");
        assertThat(balance(asha)).isEqualTo(20);
    }

    @Test
    void aDecisionIsFinal() throws Exception {
        Long id = apply(5);
        decide(id, "APPROVED");
        decide(id, "REJECTED");
        assertThat(statusOf(id)).isEqualTo(LeaveStatus.APPROVED);
        assertThat(balance(asha)).isEqualTo(15);

        LeaveRequest request = leaves.findById(id).orElseThrow();
        assertThatThrownBy(request::reject).isInstanceOf(IllegalStateException.class);
    }

    @RepeatedTest(5)
    void simultaneousRejectionsRefundOnce() throws Exception {
        Long id = apply(5);
        List<Boolean> changed = together(8, () -> callAs(admin, () -> service.decide(id, LeaveStatus.REJECTED)));
        assertThat(changed).containsOnlyOnce(true);
        assertThat(balance(asha)).isEqualTo(20);
    }

    @RepeatedTest(5)
    void simultaneousApprovalAndRejectionLeaveOneConsistentResult() throws Exception {
        Long id = apply(5);
        var turn = new java.util.concurrent.atomic.AtomicInteger();
        List<Boolean> changed = together(8, () -> {
            LeaveStatus decision = turn.getAndIncrement() % 2 == 0 ? LeaveStatus.APPROVED : LeaveStatus.REJECTED;
            return callAs(admin, () -> service.decide(id, decision));
        });
        assertThat(changed).containsOnlyOnce(true);
        assertThat(balance(asha)).isEqualTo(statusOf(id) == LeaveStatus.APPROVED ? 15 : 20);
    }

    @RepeatedTest(5)
    void simultaneousRequestsCannotOverlapOrOverdraw() throws Exception {
        List<Boolean> ok = together(6, () -> {
            try {
                return callAs(asha, () -> { service.apply(asha.getId(), "Trip", start, start.plusDays(11)); return true; });
            } catch (cems.services.RuleViolation e) {
                return false;
            }
        });
        assertThat(ok).containsOnlyOnce(true);
        assertThat(balance(asha)).isEqualTo(8);
    }

    @Test
    void onlyApprovedAndRejectedAreDecisions() throws Exception {
        Long id = apply(2);
        for (String bad : List.of("PENDING", "UNKNOWN", "WEIRD", "")) {
            mvc.perform(post("/admin/leave/" + id + "/decision").param("decision", bad).with(csrf()).with(as(admin))).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/admin/leave/999999/decision").param("decision", "APPROVED").with(csrf()).with(as(admin))).andExpect(status().isNotFound());
        assertThat(statusOf(id)).isEqualTo(LeaveStatus.PENDING);
    }

    @Test
    void mistakesAreShownBesideTheFieldAndKeepWhatWasTyped() throws Exception {
        apply(3);
        String overlapping = start.plusDays(1).toString();
        mvc.perform(post("/me/leave").param("reason", "Family visit").param("startDate", overlapping).param("endDate", overlapping).with(csrf()).with(as(asha)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(allOf(containsString("overlap a request"), containsString("value=\"Family visit\""), containsString("value=\"" + overlapping + "\""))));
        mvc.perform(post("/me/leave").param("reason", "x").param("startDate", start.plusDays(40).toString()).param("endDate", start.plusDays(31).toString()).with(csrf()).with(as(asha)))
                .andExpect(content().string(containsString("be before the start date")));
        mvc.perform(post("/me/leave").param("reason", "x").param("startDate", start.plusDays(31).toString()).param("endDate", start.plusDays(80).toString()).with(csrf()).with(as(asha)))
                .andExpect(content().string(containsString("you have 17 left")));
        mvc.perform(post("/me/leave").param("reason", " ").param("startDate", "nonsense").param("endDate", "").with(csrf()).with(as(asha)))
                .andExpect(content().string(allOf(containsString("Enter a reason."), containsString("Enter a valid first day."), containsString("Choose an end date."))));
        assertThat(balance(asha)).isEqualTo(17);
    }

    @Test
    void datesOutsideTheWindowAreRefusedBesideTheField() throws Exception {
        LocalDate today = LocalDate.now();
        int back = LeaveService.WINDOW.daysBack(), ahead = LeaveService.WINDOW.daysAhead();
        String[][] refused = {
                {"+10000-01-01", "+10000-01-01", "startDate", "days ahead"},
                {"0001-01-01", "0001-01-01", "startDate", "days ago"},
                {"9999-12-30", "9999-12-30", "startDate", "days ahead"},
                {today.minusDays(back + 1).toString(), today.toString(), "startDate", "days ago"},
                {today.toString(), today.plusDays(ahead + 1).toString(), "endDate", "days ahead"},
        };
        for (String[] r : refused) {
            mvc.perform(post("/me/leave").param("reason", "Trip").param("startDate", r[0]).param("endDate", r[1]).with(csrf()).with(as(asha)))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().string(allOf(containsString("id=\"" + r[2] + "-error\""), containsString(r[3]), containsString("value=\"" + r[0] + "\""))));
        }
        assertThat(leaves.findByEmployee(asha.getId())).isEmpty();
        assertThat(balance(asha)).isEqualTo(20);

        callAs(asha, () -> { service.apply(asha.getId(), "Was ill", today.minusDays(back), today.minusDays(back)); return null; });
        callAs(asha, () -> { service.apply(asha.getId(), "Far trip", today.plusDays(ahead), today.plusDays(ahead)); return null; });
        assertThat(balance(asha)).isEqualTo(18);
    }

    @Test
    void oneDayIsNotWrittenAsOneDays() throws Exception {
        asha.setLeaveBalance(1);
        employees.save(asha);
        mvc.perform(get("/me/leave").with(as(asha))).andExpect(content().string(allOf(containsString("</strong> day left"), not(containsString("days left")))));
        String[][] pages = {{"/", "asha"}, {"/team", "vikram"}, {"/team/" + asha.getId(), "vikram"},
                {"/admin/people", "ada"}, {"/admin/people/" + asha.getId(), "ada"}};
        for (String[] page : pages) {
            var who = switch (page[1]) { case "asha" -> asha; case "vikram" -> vikram; default -> admin; };
            mvc.perform(get(page[0]).with(as(who))).andExpect(content().string(allOf(containsString("1 day"), not(containsString("1 days")))));
        }
        mvc.perform(post("/me/leave").param("reason", "Trip").param("startDate", start.toString()).param("endDate", start.plusDays(1).toString()).with(csrf()).with(as(asha)))
                .andExpect(content().string(containsString("That is 2 days, and you have 1 left.")));
        callAs(asha, () -> { service.apply(asha.getId(), "Trip", start, start); return null; });
        mvc.perform(get("/admin/people").with(as(admin))).andExpect(content().string(containsString("0 days")));
        mvc.perform(get("/").with(as(admin))).andExpect(content().string(allOf(containsString("1 day"), not(containsString("1 days")))));
    }

    private void cancel(Long id, cems.models.Employee who, String notice) throws Exception {
        mvc.perform(post("/me/leave/" + id + "/cancel").with(csrf()).with(as(who))).andExpect(redirectedUrl("/me/leave")).andExpect(flash().attribute("notice", containsString(notice)));
    }

    @Test
    void theOwnerCancelsAPendingRequestOnceAndGetsTheDaysBack() throws Exception {
        Long id = apply(5);
        mvc.perform(get("/me/leave").with(as(asha))).andExpect(content().string(containsString("/me/leave/" + id + "/cancel")));
        cancel(id, asha, "Leave cancelled.");
        assertThat(statusOf(id)).isEqualTo(LeaveStatus.CANCELLED);
        assertThat(balance(asha)).isEqualTo(20);
        cancel(id, asha, "already been decided");
        assertThat(balance(asha)).isEqualTo(20);
        mvc.perform(get("/me/leave").with(as(asha))).andExpect(content().string(allOf(containsString("Cancelled"), not(containsString("/cancel")))));

        decide(id, "REJECTED");
        decide(id, "APPROVED");
        assertThat(statusOf(id)).isEqualTo(LeaveStatus.CANCELLED);
        assertThat(balance(asha)).isEqualTo(20);
        apply(5); // the cancelled dates are free again
        assertThat(balance(asha)).isEqualTo(15);
    }

    @Test
    void onlyTheOwnerCanCancelAndOnlyWhilePending() throws Exception {
        Long id = apply(5);
        mvc.perform(post("/me/leave/" + id + "/cancel").with(csrf()).with(as(rohan))).andExpect(status().isNotFound());
        mvc.perform(post("/me/leave/" + id + "/cancel").with(csrf()).with(as(admin))).andExpect(status().isForbidden());
        mvc.perform(post("/me/leave/" + id + "/cancel").with(as(asha))).andExpect(redirectedUrl("/login?expired"));
        assertThat(statusOf(id)).isEqualTo(LeaveStatus.PENDING);

        decide(id, "APPROVED");
        cancel(id, asha, "already been decided");
        assertThat(statusOf(id)).isEqualTo(LeaveStatus.APPROVED);
        assertThat(balance(asha)).isEqualTo(15);
    }

    @RepeatedTest(5)
    void simultaneousCancellationsAndRejectionsRefundOnce() throws Exception {
        Long id = apply(5);
        var turn = new java.util.concurrent.atomic.AtomicInteger();
        List<Boolean> changed = together(8, () -> turn.getAndIncrement() % 2 == 0
                ? callAs(asha, () -> service.cancel(asha.getId(), id))
                : callAs(admin, () -> service.decide(id, LeaveStatus.REJECTED)));
        assertThat(changed).containsOnlyOnce(true);
        assertThat(balance(asha)).isEqualTo(20);
    }

    @Test
    void recentLeaveOnTheOverviewIsTheLatestRequested() throws Exception {
        for (int i = 1; i <= 5; i++) {
            LocalDate day = start.plusDays(50 - i * 10); // each request is earlier in the year than the last
            callAs(asha, () -> { service.apply(asha.getId(), "Trip", day, day); return null; });
        }
        var recent = callAs(asha, () -> dashboards.forEmployee(asha.getId())).recentLeave();
        assertThat(recent).extracting(cems.dto.Views.Leave::start).containsExactly(start, start.plusDays(10), start.plusDays(20), start.plusDays(30));
    }

    @Test
    void aRejectedRequestDoesNotBlockTheSameDates() throws Exception {
        decide(apply(3), "REJECTED");
        apply(3);
        assertThat(balance(asha)).isEqualTo(17);
    }

    @Test
    void anUnrecognisedStatusFromOldDataIsShownNotFatal() throws Exception {
        Long id = apply(1);
        jdbc.update("update leave_request set status = 'WEIRD' where id = ?", id);
        mvc.perform(get("/admin/leave").with(as(admin))).andExpect(status().isOk()).andExpect(content().string(containsString("Unknown")));
        decide(id, "REJECTED");
        assertThat(balance(asha)).isEqualTo(19);
    }
}
