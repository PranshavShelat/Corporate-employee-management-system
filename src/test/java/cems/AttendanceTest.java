package cems;

import cems.models.AttendanceRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Shifts, including one left open past midnight. */
class AttendanceTest extends IntegrationTest {
    private final LocalDate yesterday = LocalDate.now().minusDays(1);

    private AttendanceRecord reload(AttendanceRecord a) {
        return attendance.findById(a.getRecordId()).orElseThrow();
    }

    @Test
    void aShiftLeftOpenYesterdayIsShownAndClosedByTheNextClockOut() throws Exception {
        AttendanceRecord open = openShift(asha, yesterday);
        for (String page : new String[]{"/", "/me/attendance"}) {
            mvc.perform(get(page).with(as(asha))).andExpect(content().string(allOf(containsString("You have an open shift from"),
                    containsString("/me/attendance/clock-out"), not(containsString("Not clocked in")), not(containsString("/me/attendance/clock-in")))));
        }
        mvc.perform(get("/team").with(as(vikram))).andExpect(content().string(containsString("Shift open since")));

        mvc.perform(post("/me/attendance/clock-in").with(csrf()).with(as(asha))).andExpect(redirectedUrl("/")).andExpect(flash().attribute("notice", containsString("is still open")));
        assertThat(attendance.findByEmployee(asha.getId())).hasSize(1);

        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", containsString("Clocked out of your shift from")));
        AttendanceRecord closed = reload(open);
        assertThat(closed.getTimeOut()).isNotNull();
        assertThat(closed.getHoursWorked()).isGreaterThan(15); // from 09:00 yesterday, across midnight

        mvc.perform(post("/me/attendance/clock-in").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", "Clocked in."));
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", "Clocked out."));
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", "There is no open shift to clock out of."));
        assertThat(attendance.findByEmployee(asha.getId())).hasSize(2).allMatch(a -> a.getTimeOut() != null);
    }

    @Test
    void anAdministratorClosesAForgottenShiftAtTheTimeEntered() throws Exception {
        AttendanceRecord open = openShift(asha, yesterday);
        String close = "/admin/attendance/" + open.getRecordId() + "/close";
        mvc.perform(get("/admin/attendance").with(as(admin))).andExpect(content().string(containsString(close)));

        for (String[] bad : new String[][]{{"", "Enter the time they left"}, {"25:99", "Enter the time they left"}, {"08:30", "after they clocked in, at 09:00"}}) {
            mvc.perform(post(close).param("timeOut", bad[0]).with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity())
                    .andExpect(content().string(allOf(containsString(bad[1]), containsString("value=\"" + bad[0] + "\""), containsString("aria-describedby=\"timeOut-error\""))));
        }
        assertThat(reload(open).getTimeOut()).isNull();
        mvc.perform(get(close).with(as(admin))).andExpect(redirectedUrl("/admin/attendance"));

        mvc.perform(post(close).param("timeOut", "17:30").with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/attendance")).andExpect(flash().attribute("notice", "Shift closed."));
        assertThat(reload(open).getTimeOut()).isEqualTo(LocalTime.of(17, 30));
        assertThat(reload(open).getHoursWorked()).isEqualTo(8.5f);
        mvc.perform(post(close).param("timeOut", "18:00").with(csrf()).with(as(admin))).andExpect(flash().attribute("notice", containsString("already closed")));
        assertThat(reload(open).getTimeOut()).isEqualTo(LocalTime.of(17, 30));
        mvc.perform(get("/admin/attendance").with(as(admin))).andExpect(content().string(not(containsString(close))));
    }

    @Test
    void todaysShiftIsLeftToThePerson() throws Exception {
        AttendanceRecord today = openShift(asha, LocalDate.now());
        mvc.perform(get("/admin/attendance").with(as(admin))).andExpect(content().string(not(containsString("/close"))));
        mvc.perform(post("/admin/attendance/" + today.getRecordId() + "/close").param("timeOut", "23:00").with(csrf()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity()).andExpect(model().attribute("closeError", containsString("clocks out of it themselves")));
        mvc.perform(post("/admin/attendance/999999/close").param("timeOut", "17:00").with(csrf()).with(as(admin))).andExpect(status().isNotFound());
        assertThat(reload(today).getTimeOut()).isNull();
    }
}
