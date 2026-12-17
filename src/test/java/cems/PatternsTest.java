package cems;

import cems.models.*;
import cems.patterns.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.*;

/** The design patterns on their own, without Spring. */
class PatternsTest {

    @Test
    void factoryMakesTheTypeForEachRole() {
        UserFactory factory = new UserFactory();
        for (Role role : Role.values()) assertThat(factory.createUser(role).getRole()).isEqualTo(role);
        assertThat(factory.createUser(Role.EMPLOYEE)).isExactlyInstanceOf(Employee.class);
        assertThat(factory.createUser(Role.MANAGER)).isExactlyInstanceOf(Manager.class);
        assertThat(factory.createUser(Role.ADMIN)).isExactlyInstanceOf(Administrator.class);
    }

    @Test
    void builderFillsThePeriodAndRefusesAnIncompleteSlip() {
        SalarySlip slip = new SalarySlip.Builder().withEmployee(new Employee()).withBasicPay(1000).issuedOn(LocalDate.of(2026, 12, 18)).build();
        assertThat(slip.getMonth()).isEqualTo("DECEMBER");
        assertThatThrownBy(() -> new SalarySlip.Builder().withBasicPay(1000).build()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SalarySlip.Builder().withEmployee(new Employee()).build()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SalarySlip.Builder().withEmployee(new Employee()).withBasicPay(Double.NaN).build()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aTaxStrategyCanBeSwappedWithoutTouchingTheSlip() {
        SalarySlip slip = new SalarySlip.Builder().withEmployee(new Employee()).withBasicPay(1000).build();
        slip.generate(new LowTaxStrategy());
        assertThat(slip.getNetPay()).isEqualTo(900);
        slip.generate(pay -> pay * 0.25);
        assertThat(slip.getTax()).isEqualTo(250);
        assertThat(slip.getNetPay()).isEqualTo(750);
    }

    @Test
    void prototypeCopiesAProjectAsANewOne() {
        Project original = new Project();
        original.setId(7L);
        original.setTitle("Payments");
        original.setProgressPercent(60);
        Project copy = original.clone();
        assertThat(copy.getId()).isNull();
        assertThat(copy.getTitle()).isEqualTo("Payments (Clone)");
        assertThat(copy.getProgressPercent()).isZero();
        assertThat(original.getProgressPercent()).isEqualTo(60);
    }

    @Test
    void employeeCreatesItsOwnLeaveRequestAndPaysForIt() {
        Employee e = new Employee();
        LeaveRequest r = e.createLeaveRequest("Trip", LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 6));
        assertThat(r.getEmployee()).isSameAs(e);
        assertThat(r.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(e.getLeaveBalance()).isEqualTo(17);
        r.reject();
        assertThat(e.getLeaveBalance()).isEqualTo(20);
        assertThatThrownBy(r::reject).isInstanceOf(IllegalStateException.class);
        assertThat(e.getLeaveBalance()).isEqualTo(20);
    }

    @Test
    void attendanceWorksOutItsOwnHours() {
        AttendanceRecord a = new AttendanceRecord();
        a.setTimeIn(LocalTime.of(9, 0));
        a.setTimeOut(LocalTime.of(17, 30));
        a.calculateHours();
        assertThat(a.getHoursWorked()).isEqualTo(8.5f);
    }
}
