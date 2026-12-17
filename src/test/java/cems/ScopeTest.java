package cems;

import cems.models.LeaveStatus;
import cems.services.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Managers see their own department and nobody else's; employees see and change only their own records. */
class ScopeTest extends IntegrationTest {
    @Autowired LeaveService leaveService;
    @Autowired PayrollService payrollService;
    @Autowired AttendanceService attendanceService;
    @Autowired ProjectService projectService;
    @Autowired TeamService teamService;
    @Autowired AccountService accountService;

    @Test
    void managerSeesOnlyTheirDepartment() throws Exception {
        for (String page : new String[]{"/", "/team"}) {
            mvc.perform(get(page).with(as(vikram))).andExpect(status().isOk())
                    .andExpect(content().string(allOf(containsString("Asha Nair"), not(containsString("Rohan Das")), not(containsString("Meera Iyer")))));
        }
    }

    @Test
    void managerCanOpenAMemberButNotSomeoneFromAnotherDepartment() throws Exception {
        mvc.perform(get("/team/" + asha.getId()).with(as(vikram))).andExpect(status().isOk());
        mvc.perform(get("/team/" + rohan.getId()).with(as(vikram))).andExpect(status().isNotFound());
        mvc.perform(get("/team/" + admin.getId()).with(as(vikram))).andExpect(status().isNotFound());
        mvc.perform(get("/team/999999").with(as(vikram))).andExpect(status().isNotFound());
    }

    @Test
    void managerWithoutADepartmentSeesNobody() throws Exception {
        vikram.setDepartment(null);
        employees.save(vikram);
        mvc.perform(get("/team").with(as(vikram))).andExpect(status().isOk()).andExpect(content().string(not(containsString("Asha Nair"))));
        mvc.perform(get("/team/" + asha.getId()).with(as(vikram))).andExpect(status().isNotFound());
    }

    @Test
    void movingAManagerTakesEffectWithoutSigningInAgain() throws Exception {
        var session = as(vikram); // the principal in the session is the old one
        vikram.setDepartment(design);
        employees.save(vikram);
        mvc.perform(get("/team/" + asha.getId()).with(session)).andExpect(status().isNotFound());
        mvc.perform(get("/team/" + rohan.getId()).with(session)).andExpect(status().isOk());
    }

    @Test
    void payIsNotShownToTheManager() throws Exception {
        callAs(admin, () -> payrollService.generate(asha.getId(), new BigDecimal("4321")));
        mvc.perform(get("/team/" + asha.getId()).with(as(vikram))).andExpect(content().string(not(containsString("4,321"))));
    }

    @Test
    void employeePagesHoldOnlyTheirOwnRecords() throws Exception {
        callAs(admin, () -> payrollService.generate(rohan.getId(), new BigDecimal("4321")));
        callAs(rohan, () -> { leaveService.apply(rohan.getId(), "Rohan's trip", LocalDate.now(), LocalDate.now()); return null; });
        mvc.perform(get("/me/payslips").with(as(asha))).andExpect(content().string(not(containsString("4,321"))));
        mvc.perform(get("/me/leave").with(as(asha))).andExpect(content().string(not(containsString("trip"))));
        mvc.perform(get("/me/projects").with(as(asha))).andExpect(content().string(allOf(containsString("Payments"), not(containsString("Branding")))));
        mvc.perform(get("/me/payslips").with(as(rohan))).andExpect(content().string(containsString("4,321.00")));
    }

    @Test
    void progressCanOnlyBeSetOnAnAssignedProject() throws Exception {
        mvc.perform(post("/me/projects/" + payments.getId() + "/progress").param("progress", "40").with(csrf()).with(as(asha))).andExpect(redirectedUrl("/me/projects"));
        mvc.perform(post("/me/projects/" + branding.getId() + "/progress").param("progress", "40").with(csrf()).with(as(asha))).andExpect(status().isNotFound());
        mvc.perform(post("/me/projects/" + payments.getId() + "/progress").param("progress", "40").with(csrf()).with(as(vikram))).andExpect(status().isNotFound());
        assertThat(projects.findById(payments.getId()).orElseThrow().getProgressPercent()).isEqualTo(40);
        assertThat(projects.findById(branding.getId()).orElseThrow().getProgressPercent()).isZero();
    }

    /** An id added to the form is ignored: the person always comes from the session. */
    @Test
    void idsSentInAFormCannotRedirectItToSomeoneElse() throws Exception {
        String today = LocalDate.now().toString();
        mvc.perform(post("/me/leave").param("reason", "Trip").param("startDate", today).param("endDate", today)
                .param("employeeId", "" + rohan.getId()).param("empId", "" + rohan.getId()).param("employee.id", "" + rohan.getId()).with(csrf()).with(as(asha)));
        mvc.perform(post("/me/attendance/clock-in").param("employeeId", "" + rohan.getId()).with(csrf()).with(as(asha)));
        assertThat(balance(asha)).isEqualTo(19);
        assertThat(balance(rohan)).isEqualTo(20);
        assertThat(attendance.findByEmployee(asha.getId())).hasSize(1);
        assertThat(attendance.findByEmployee(rohan.getId())).isEmpty();
    }

    /** The second line of defence: services refuse even if a controller passed the wrong id. */
    @Test
    void servicesRefuseAnotherPersonsId() {
        Long other = rohan.getId();
        assertThatThrownBy(() -> callAs(asha, () -> leaveService.history(other))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> callAs(asha, () -> payrollService.of(other))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> callAs(asha, () -> attendanceService.clockIn(other))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> callAs(asha, () -> projectService.assignedTo(other))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> callAs(vikram, () -> teamService.members(meera.getId()))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> callAs(asha, () -> { accountService.changePassword(other, PASSWORD, "new-password", "new-password", ""); return null; })).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> callAs(vikram, () -> leaveService.decide(1L, LeaveStatus.APPROVED))).isInstanceOf(AccessDeniedException.class);
    }
}
