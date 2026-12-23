package cems;

import cems.models.AttendanceRecord;
import cems.models.Employee;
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
    void aShiftLeftOpenYesterdayIsClosedAtTheTimeThePersonEnters() throws Exception {
        AttendanceRecord open = openShift(asha, yesterday);
        for (String page : new String[]{"/", "/me/attendance"}) {
            mvc.perform(get(page).with(as(asha))).andExpect(content().string(allOf(containsString("You have an open shift from"), containsString("/me/attendance/close-open"),
                    containsString("min=\"" + yesterday + "\""), not(containsString("/me/attendance/clock-out")), not(containsString("Not clocked in")), not(containsString("/me/attendance/clock-in")))));
        }
        mvc.perform(get("/team").with(as(vikram))).andExpect(content().string(containsString("Shift open since")));

        mvc.perform(post("/me/attendance/clock-in").with(csrf()).with(as(asha))).andExpect(redirectedUrl("/")).andExpect(flash().attribute("notice", containsString("is still open")));
        // Clocking out no longer counts every hour up to now.
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", containsString("is still open. Enter when you left it")));
        assertThat(reload(open).getTimeOut()).isNull();

        mvc.perform(post("/me/attendance/close-open").param("leftOn", yesterday.toString()).param("timeOut", "08:00").with(csrf()).with(as(asha)))
                .andExpect(status().isUnprocessableEntity()).andExpect(content().string(allOf(containsString("after the clock-in, at 09:00"), containsString("aria-describedby=\"shift-error\""))));
        mvc.perform(post("/me/attendance/close-open").param("leftOn", yesterday.plusDays(1).toString()).param("timeOut", "09:30").with(csrf()).with(as(asha)))
                .andExpect(status().isUnprocessableEntity()).andExpect(model().attribute("shiftError", containsString("at most 24 hours")));
        mvc.perform(post("/me/attendance/close-open").param("leftOn", yesterday.toString()).param("timeOut", "").with(csrf()).with(as(asha)))
                .andExpect(status().isUnprocessableEntity()).andExpect(model().attribute("shiftError", "Enter the time you left, such as 17:30."));
        mvc.perform(get("/me/attendance/close-open").with(as(asha))).andExpect(redirectedUrl("/me/attendance"));
        assertThat(reload(open).getTimeOut()).isNull();

        mvc.perform(post("/me/attendance/close-open").param("leftOn", yesterday.toString()).param("timeOut", "17:00").with(csrf()).with(as(asha)))
                .andExpect(redirectedUrl("/")).andExpect(flash().attribute("notice", containsString("Closed your shift from")));
        assertThat(reload(open).getHoursWorked()).isEqualTo(8f);
        mvc.perform(post("/me/attendance/close-open").param("leftOn", yesterday.toString()).param("timeOut", "18:00").with(csrf()).with(as(asha)))
                .andExpect(flash().attribute("notice", "There is no earlier shift left open."));
        assertThat(reload(open).getTimeOut()).isEqualTo(LocalTime.of(17, 0));

        mvc.perform(post("/me/attendance/clock-in").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", "Clocked in."));
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", "Clocked out."));
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", "There is no open shift to clock out of."));
        assertThat(attendance.findByEmployee(asha.getId())).hasSize(2).allMatch(a -> a.getTimeOut() != null);
    }

    /** An open shift that started this long before now, on whatever day that was. */
    AttendanceRecord startedAgo(Employee e, java.time.Duration ago) {
        java.time.LocalDateTime start = java.time.LocalDateTime.now().minus(ago).withNano(0);
        AttendanceRecord a = openShift(e, start.toLocalDate());
        a.setTimeIn(start.toLocalTime());
        return attendance.save(a);
    }

    @Test
    void clockOutEndsANightShiftAfterMidnight() throws Exception {
        // Started 15h59m ago: on the previous day whenever this runs before 15:59.
        AttendanceRecord night = startedAgo(asha, java.time.Duration.ofHours(15).plusMinutes(59));
        mvc.perform(get("/me/attendance").with(as(asha))).andExpect(content().string(allOf(containsString("/me/attendance/clock-out"), not(containsString("/me/attendance/close-open")))));
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("notice", night.getDate().equals(LocalDate.now()) ? equalTo("Clocked out.") : containsString("Clocked out of your shift from")));
        assertThat(reload(night).getTimeOut()).isNotNull();
        assertThat(reload(night).getHoursWorked()).isBetween(15.9f, 16f);

        // A fixed night shift: 21:30 yesterday to now, if that is within 16 hours.
        AttendanceRecord fixed = openShift(rohan, yesterday);
        fixed.setTimeIn(LocalTime.of(21, 30));
        attendance.save(fixed);
        boolean recent = yesterday.atTime(21, 30).isAfter(java.time.LocalDateTime.now().minusHours(16));
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(rohan)))
                .andExpect(flash().attribute("notice", recent ? containsString("Clocked out of your shift from") : containsString("Enter when you left it")));
        assertThat(reload(fixed).getTimeOut() != null).isEqualTo(recent);
    }

    @Test
    void anOpenShiftOlderThanSixteenHoursNeedsTheLeavingTime() throws Exception {
        AttendanceRecord old = startedAgo(asha, java.time.Duration.ofHours(16).plusMinutes(1));
        mvc.perform(get("/me/attendance").with(as(asha))).andExpect(content().string(allOf(containsString("/me/attendance/close-open"), not(containsString("/me/attendance/clock-out")))));
        mvc.perform(post("/me/attendance/clock-out").with(csrf()).with(as(asha))).andExpect(flash().attribute("notice", containsString("Enter when you left it")));
        assertThat(reload(old).getTimeOut()).isNull();
    }

    @Test
    void anAdministratorClosesAForgottenShiftAtTheTimeEntered() throws Exception {
        AttendanceRecord open = openShift(asha, yesterday);
        String close = "/admin/attendance/" + open.getRecordId() + "/close";
        mvc.perform(get("/admin/attendance").with(as(admin))).andExpect(content().string(containsString(close)));

        for (String[] bad : new String[][]{{"", "Enter the time they left"}, {"25:99", "Enter the time they left"}, {"08:30", "after the clock-in, at 09:00"}}) {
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
    void anOvernightShiftClosesOnTheNextDayWithinTwentyFourHours() throws Exception {
        LocalDate twoDaysAgo = LocalDate.now().minusDays(2);
        AttendanceRecord open = openShift(asha, twoDaysAgo);
        String close = "/admin/attendance/" + open.getRecordId() + "/close";
        mvc.perform(get("/admin/attendance").with(as(admin))).andExpect(content().string(allOf(containsString("type=\"date\" name=\"leftOn\""),
                containsString("min=\"" + twoDaysAgo + "\""), containsString("max=\"" + twoDaysAgo.plusDays(1) + "\""))));
        String[][] bad = {{twoDaysAgo.toString(), "08:00", "after the clock-in, at 09:00 on "}, {twoDaysAgo.plusDays(1).toString(), "09:01", "at most 24 hours. Enter a time up to 09:00 on "},
                {twoDaysAgo.plusDays(2).toString(), "08:00", "at most 24 hours"}};
        for (String[] b : bad) {
            mvc.perform(post(close).param("leftOn", b[0]).param("timeOut", b[1]).with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity())
                    .andExpect(content().string(containsString(b[2])));
        }
        mvc.perform(post(close).param("leftOn", "not a day").param("timeOut", "02:00").with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity())
                .andExpect(model().attribute("closeError", "Enter the day they left.")).andExpect(content().string(containsString("aria-describedby=\"timeOut-error\"")));
        assertThat(reload(open).getTimeOut()).isNull();

        mvc.perform(post(close).param("leftOn", twoDaysAgo.plusDays(1).toString()).param("timeOut", "02:00").with(csrf()).with(as(admin)))
                .andExpect(redirectedUrl("/admin/attendance")).andExpect(flash().attribute("notice", "Shift closed."));
        assertThat(reload(open).getTimeOut()).isEqualTo(LocalTime.of(2, 0));
        assertThat(reload(open).getHoursWorked()).isEqualTo(17f);
        mvc.perform(get("/admin/attendance").with(as(admin))).andExpect(content().string(containsString("next day")));
        mvc.perform(get("/me/attendance").with(as(asha))).andExpect(content().string(containsString("next day")));

        // A shift from yesterday can't be closed at a time that hasn't come yet.
        LocalTime later = LocalTime.now().plusMinutes(10);
        if (later.isAfter(LocalTime.now())) {
            AttendanceRecord recent = openShift(rohan, LocalDate.now().minusDays(1));
            recent.setTimeIn(later);
            attendance.save(recent);
            mvc.perform(post("/admin/attendance/" + recent.getRecordId() + "/close").param("leftOn", LocalDate.now().toString()).param("timeOut", later.minusMinutes(1).withSecond(0).withNano(0).toString())
                    .with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity()).andExpect(model().attribute("closeError", containsString("hasn't come yet")));
        }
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
