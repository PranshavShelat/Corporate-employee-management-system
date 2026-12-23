package cems;

import cems.models.*;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The administrator's forms: people, departments, projects and payroll. */
class AdminTest extends IntegrationTest {

    @Test
    void createsAnEmployeeOrAManagerWithAHashedPassword() throws Exception {
        mvc.perform(post("/admin/people").param("name", " Nila Bose ").param("username", "nila").param("password", "first-pass").param("role", "MANAGER")
                .param("departmentId", "" + design.getId()).with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/people"));
        User nila = users.findAllByUsernameIgnoreCase("nila").get(0);
        assertThat(nila).isInstanceOf(Manager.class);
        assertThat(nila.getName()).isEqualTo("Nila Bose");
        assertThat(encoder.matches("first-pass", nila.getPasswordHash())).isTrue();
    }

    @Test
    void cannotCreateAnAdministratorOrAnInventedRole() throws Exception {
        for (String role : List.of("ADMIN", "SUPERUSER", "manager ; drop", "")) {
            mvc.perform(post("/admin/people").param("name", "Eve").param("username", "eve").param("password", "first-pass").param("role", role).with(csrf()).with(as(admin)))
                    .andExpect(status().isUnprocessableEntity()).andExpect(content().string(containsString("Choose Employee or Manager.")));
        }
        assertThat(users.findAllByUsernameIgnoreCase("eve")).isEmpty();
    }

    @Test
    void mistakesKeepWhatWasTypedButNeverThePassword() throws Exception {
        mvc.perform(post("/admin/people").param("name", "Nila Bose").param("username", "ASHA").param("password", "secret-typed").param("role", "MANAGER").with(csrf()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(allOf(containsString("That username is taken."), containsString("value=\"Nila Bose\""), containsString("value=\"ASHA\""), not(containsString("secret-typed")))));
        mvc.perform(post("/admin/people").param("name", "").param("username", "a b").param("password", "short").param("role", "EMPLOYEE").with(csrf()).with(as(admin)))
                .andExpect(content().string(containsString("Enter a name.")));
        mvc.perform(post("/admin/people").param("name", "N").param("username", "nila").param("password", "short").param("role", "EMPLOYEE").with(csrf()).with(as(admin)))
                .andExpect(content().string(containsString("Use at least 8 characters.")));
    }

    @Test
    void aNewPersonFormShowsEveryProblemAtOnce() throws Exception {
        mvc.perform(post("/admin/people").param("name", "").param("username", "a b").param("password", "short").param("role", "EMPLOYEE").with(csrf()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(allOf(containsString("id=\"name-error\">Enter a name."), containsString("id=\"username-error\">Use 3 to 40"),
                        containsString("id=\"password-error\">Use at least 8 characters."))));
        mvc.perform(post("/admin/people").param("name", "Nila Bose").param("username", "Asha").param("password", "short").param("role", "MANAGER").with(csrf()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(allOf(containsString("id=\"username-error\">That username is taken."), containsString("id=\"password-error\">Use at least 8"),
                        not(containsString("id=\"name-error\"")))));
        mvc.perform(post("/admin/people").param("name", "").param("username", "nila").param("password", "first-pass").param("role", "EMPLOYEE").with(csrf()).with(as(admin)))
                .andExpect(content().string(allOf(containsString("id=\"name-error\""), not(containsString("id=\"username-error\"")), not(containsString("id=\"password-error\"")))));
        assertThat(users.findAllByUsernameIgnoreCase("nila")).isEmpty();
    }

    @Test
    void noPageShowsAHash() throws Exception {
        for (String page : List.of("/", "/admin/people", "/admin/people/" + asha.getId(), "/admin/departments/" + engineering.getId())) {
            mvc.perform(get(page).with(as(admin))).andExpect(content().string(not(containsString("$2a$"))));
        }
    }

    @Test
    void namesAreEscaped() throws Exception {
        asha.setName("<script>alert(1)</script>");
        employees.save(asha);
        mvc.perform(get("/admin/people").with(as(admin))).andExpect(content().string(not(containsString("<script>"))));
    }

    @Test
    void anAdministratorCannotBeManagedAsAnEmployee() throws Exception {
        mvc.perform(get("/admin/people").with(as(admin))).andExpect(content().string(not(containsString("/admin/people/" + admin.getId() + "\""))));
        mvc.perform(post("/admin/people/" + admin.getId() + "/delete").with(csrf()).with(as(admin))).andExpect(status().isNotFound());
        assertThat(administrators.count()).isEqualTo(1);
    }

    @Test
    void deletingADepartmentKeepsItsPeople() throws Exception {
        mvc.perform(post("/admin/departments/" + engineering.getId() + "/delete").with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/departments"));
        assertThat(departments.existsById(engineering.getId())).isFalse();
        assertThat(employees.findRoster()).hasSize(4);
        assertThat(employees.findById(asha.getId()).orElseThrow().getDepartment()).isNull();
    }

    @Test
    void aDepartmentNameIsRefusedIfItIsAlreadyUsed() throws Exception {
        mvc.perform(post("/admin/departments").param("name", " engineering ").param("location", "Pune").with(csrf()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity()).andExpect(content().string(containsString("There is already a department with that name.")));
        assertThat(departments.count()).isEqualTo(2);
    }

    @RepeatedTest(5)
    void simultaneousDepartmentsWithTheSameNameMakeOne() throws Exception {
        List<Integer> statuses = together(8, () -> mvc.perform(post("/admin/departments").param("name", "Legal").param("location", "Pune").with(csrf()).with(as(admin)))
                .andReturn().getResponse().getStatus());
        assertThat(statuses).containsOnlyOnce(302).containsOnly(302, 422);
        assertThat(departments.findAll()).filteredOn(d -> d.getDeptName().equals("Legal")).hasSize(1);
    }

    @Test
    void addingToAProjectWithNoneChosenSaysSoBesideTheField() throws Exception {
        String add = "/admin/people/" + vikram.getId() + "/projects";
        for (String chosen : new String[]{null, "", "abc"}) {
            var req = post(add).with(csrf()).with(as(admin));
            if (chosen != null) req.param("projectId", chosen);
            mvc.perform(req).andExpect(status().isUnprocessableEntity())
                    .andExpect(content().string(allOf(containsString("id=\"projectId-error\">Choose a project."), containsString("aria-describedby=\"projectId-error\""))));
        }
        mvc.perform(post(add).param("projectId", "999999").with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(containsString("That project no longer exists.")));
        assertThat(projects.findAssignedTo(vikram.getId())).isEmpty();
    }

    @Test
    void projectsCanBeAssignedOnceClonedRenamedAndDeleted() throws Exception {
        String person = "/admin/people/" + vikram.getId() + "/projects";
        for (int i = 0; i < 2; i++) mvc.perform(post(person).param("projectId", "" + payments.getId()).with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        assertThat(projects.findAssignedTo(vikram.getId())).hasSize(1);
        mvc.perform(post(person + "/" + payments.getId() + "/remove").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        assertThat(projects.findAssignedTo(vikram.getId())).isEmpty();

        jdbc.update("update project set progress_percent = 70 where id = ?", payments.getId());
        mvc.perform(post("/admin/projects/" + payments.getId() + "/clone").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        Project copy = projects.findAll().stream().filter(p -> p.getTitle().equals("Payments (Clone)")).findFirst().orElseThrow();
        assertThat(copy.getProgressPercent()).isZero();
        assertThat(projects.findById(payments.getId()).orElseThrow().getProgressPercent()).isEqualTo(70);

        mvc.perform(post("/admin/projects/" + copy.getId() + "/rename").param("title", "Payments 2").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        mvc.perform(post("/admin/projects/" + copy.getId() + "/rename").param("title", " ").with(csrf()).with(as(admin))).andExpect(content().string(containsString("Enter a title.")));
        assertThat(projects.findById(copy.getId()).orElseThrow().getTitle()).isEqualTo("Payments 2");

        mvc.perform(post("/admin/projects/" + payments.getId() + "/delete").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        assertThat(projects.existsById(payments.getId())).isFalse();
        assertThat(employees.existsById(asha.getId())).isTrue();
    }

    @Test
    void aCloneOfALongTitleStillFitsAndCanBeRenamed() throws Exception {
        String longTitle = "P".repeat(146); // 146 + " (Clone)" would be 154
        payments.setTitle(longTitle);
        projects.save(payments);
        Long from = payments.getId();
        for (int i = 0; i < 3; i++) {
            String next = mvc.perform(post("/admin/projects/" + from + "/clone").with(csrf()).with(as(admin))).andReturn().getResponse().getRedirectedUrl();
            from = Long.valueOf(next.substring(next.lastIndexOf('/') + 1));
        }
        Project latest = projects.findById(from).orElseThrow();
        assertThat(latest.getTitle()).hasSize(Project.MAX_TITLE).endsWith("\u2026 (Clone)").doesNotContain("(Clone) (Clone)");
        mvc.perform(post("/admin/projects/" + latest.getId() + "/rename").param("title", latest.getTitle()).with(csrf()).with(as(admin)))
                .andExpect(redirectedUrl("/admin/projects/" + latest.getId()));

        Project old = project("Q".repeat(250)); // a title from before the form had a limit
        mvc.perform(post("/admin/projects/" + old.getId() + "/clone").with(csrf()).with(as(admin))).andExpect(status().is3xxRedirection());
        assertThat(projects.findAll()).filteredOn(p -> p.getTitle().startsWith("QQ") && p.getTitle().endsWith("(Clone)")).singleElement()
                .satisfies(p -> assertThat(p.getTitle()).hasSize(Project.MAX_TITLE));

        mvc.perform(post("/admin/projects/" + branding.getId() + "/clone").with(csrf()).with(as(admin)));
        Project copy = projects.findAll().stream().filter(p -> p.getTitle().equals("Branding (Clone)")).findFirst().orElseThrow();
        mvc.perform(post("/admin/projects/" + copy.getId() + "/clone").with(csrf()).with(as(admin)));
        assertThat(projects.findAll()).filteredOn(p -> p.getTitle().equals("Branding (Clone)")).hasSize(2);
    }

    @Test
    void payrollIssuesASlipAndExplainsBadAmounts() throws Exception {
        mvc.perform(post("/admin/payroll").param("employeeId", "" + asha.getId()).param("basicPay", "5000").with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/payroll"));
        SalarySlip slip = slips.findByEmployee(asha.getId()).get(0);
        assertThat(slip.getTax()).isEqualTo(500);
        assertThat(slip.getNetPay()).isEqualTo(4500);
        for (String bad : List.of("-5", "0", "abc", "", "NaN", "1e99")) {
            mvc.perform(post("/admin/payroll").param("employeeId", "" + asha.getId()).param("basicPay", bad).with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity());
        }
        mvc.perform(post("/admin/payroll").param("employeeId", "" + admin.getId()).param("basicPay", "5000").with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity());
        assertThat(slips.count()).isEqualTo(1);
    }

    @Test
    void aSecondPayslipInTheSameMonthIsRefused() throws Exception {
        mvc.perform(post("/admin/payroll").param("employeeId", "" + asha.getId()).param("basicPay", "5000").with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/payroll"));
        String month = java.time.YearMonth.now().format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.ENGLISH));
        mvc.perform(post("/admin/payroll").param("employeeId", "" + asha.getId()).param("basicPay", "5100").with(csrf()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().string(allOf(containsString("id=\"employeeId-error\">Asha Nair already has a payslip for " + month + "."),
                        containsString("aria-describedby=\"employeeId-error\""))));
        // Last month's slip doesn't count, and other people are unaffected.
        slips.deleteAll();
        slips.save(new SalarySlip.Builder().withEmployee(asha).withBasicPay(5000).issuedOn(java.time.LocalDate.now().minusMonths(1)).build());
        mvc.perform(post("/admin/payroll").param("employeeId", "" + asha.getId()).param("basicPay", "5000").with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/payroll"));
        mvc.perform(post("/admin/payroll").param("employeeId", "" + rohan.getId()).param("basicPay", "5000").with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/payroll"));
        assertThat(slips.count()).isEqualTo(3);
        // Two administrators at once still make one slip.
        slips.deleteAll();
        List<Integer> codes = together(6, () -> mvc.perform(post("/admin/payroll").param("employeeId", "" + meera.getId()).param("basicPay", "5000")
                .with(csrf()).with(as(admin))).andReturn().getResponse().getStatus());
        assertThat(slips.findByEmployee(meera.getId())).hasSize(1);
        assertThat(codes).containsOnly(302, 422);
    }

    @Test
    void twoPayslipsInAMonthShowWhenEachWasIssued() throws Exception {
        for (int day : new int[]{3, 19}) {
            SalarySlip slip = new SalarySlip.Builder().withEmployee(asha).withBasicPay(5000).issuedOn(java.time.LocalDate.of(2026, 12, day)).build();
            slips.save(slip);
        }
        for (String page : List.of("/me/payslips")) {
            mvc.perform(get(page).with(as(asha))).andExpect(content().string(allOf(containsString("Issued 3 Dec"), containsString("Issued 19 Dec"))));
        }
        mvc.perform(get("/admin/payroll").with(as(admin))).andExpect(content().string(allOf(containsString("Issued 3 Dec"), containsString("Issued 19 Dec"))));
    }

    @Test
    void thePayrollPersonErrorSaysWhatIsWrong() throws Exception {
        String[][] cases = {{"", "Choose a person."}, {"abc", "Choose a person."}, {"999999", "That person no longer exists."}};
        for (String[] c : cases) {
            mvc.perform(post("/admin/payroll").param("employeeId", c[0]).param("basicPay", "5000").with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity())
                    .andExpect(content().string(allOf(containsString("id=\"employeeId-error\">" + c[1]), containsString("aria-describedby=\"employeeId-error\""))));
        }
    }

    @Test
    void payslipAmountsAddUpToTheCent() throws Exception {
        for (String bad : List.of("2.675", "1e3", "1E3", "0x10", "5000.", ".5", "1,000")) {
            mvc.perform(post("/admin/payroll").param("employeeId", "" + asha.getId()).param("basicPay", bad).with(csrf()).with(as(admin)))
                    .andExpect(status().isUnprocessableEntity()).andExpect(content().string(containsString(bad.equals("2.675") ? "at most two decimal places" : "Enter a number, such as 5000.")));
        }
        assertThat(slips.count()).isZero();
        mvc.perform(post("/admin/payroll").param("employeeId", "" + asha.getId()).param("basicPay", " 2.67 ").with(csrf()).with(as(admin))).andExpect(redirectedUrl("/admin/payroll"));
        SalarySlip slip = slips.findByEmployee(asha.getId()).get(0);
        assertThat(slip.getBasicPay()).isEqualTo(2.67);
        assertThat(slip.getTax()).isEqualTo(0.27);
        assertThat(slip.getNetPay()).isEqualTo(2.40);
        mvc.perform(get("/me/payslips").with(as(asha))).andExpect(content().string(allOf(containsString("$2.67"), containsString("$0.27"), containsString("$2.40"))));

        SalarySlip odd = new SalarySlip.Builder().withEmployee(asha).withBasicPay(1234.45).build();
        odd.generate(pay -> pay * 0.10); // 123.445
        assertThat(odd.getTax()).isEqualTo(123.45);
        assertThat(odd.getNetPay()).isEqualTo(1111.00);
    }

    @Test
    void clockingInAndOutHappensOnceADay() throws Exception {
        for (String step : List.of("clock-out", "clock-in", "clock-in", "clock-out", "clock-out", "clock-in")) {
            mvc.perform(post("/me/attendance/" + step).with(csrf()).with(as(asha))).andExpect(redirectedUrl("/"));
        }
        List<AttendanceRecord> records = attendance.findByEmployee(asha.getId());
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getTimeOut()).isNotNull();
    }

    @Test
    void openingAnAddressAFormPostedToLandsOnItsPage() throws Exception {
        String person = "/admin/people/" + asha.getId(), project = "/admin/projects/" + payments.getId();
        mvc.perform(post(person + "/password").param("newPassword", "short").with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity());
        mvc.perform(get(person + "/password").with(as(admin))).andExpect(redirectedUrl(person));
        mvc.perform(get(person + "/projects").with(as(admin))).andExpect(redirectedUrl(person));
        mvc.perform(post(project + "/rename").param("title", " ").with(csrf()).with(as(admin))).andExpect(status().isUnprocessableEntity());
        mvc.perform(get(project + "/rename").with(as(admin))).andExpect(redirectedUrl(project));
        mvc.perform(post("/me/projects/" + payments.getId() + "/progress").param("progress", "150").with(csrf()).with(as(asha))).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/me/projects/" + payments.getId() + "/progress").with(as(asha))).andExpect(redirectedUrl("/me/projects"));
        assertThat(projects.findById(payments.getId()).orElseThrow().getTitle()).isEqualTo("Payments");
    }

    @Test
    void readingPagesChangesNothing() throws Exception {
        for (String url : List.of("/me/attendance/clock-in", "/admin/people/" + asha.getId() + "/delete", "/admin/projects/" + payments.getId() + "/clone")) {
            mvc.perform(get(url).with(as(url.startsWith("/me") ? asha : admin))).andExpect(status().isMethodNotAllowed());
        }
        assertThat(attendance.count()).isZero();
        assertThat(projects.count()).isEqualTo(2);
    }
}
