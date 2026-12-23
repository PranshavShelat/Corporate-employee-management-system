package cems.dto;

import cems.models.LeaveStatus;
import cems.models.Role;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Read-only data for the pages. Templates get these instead of entities, so no page can reach a password hash. */
public final class Views {
    private Views() {
    }

    public record Ref(Long id, String name) {}

    public record Person(Long id, String name, String username, Role role, Ref department, List<Ref> projects,
                         int leaveBalance, boolean canSignIn) {}

    public record DepartmentRow(Long id, String name, String location, int headcount, List<String> managers) {}

    public record DepartmentDetail(Long id, String name, String location, List<Person> members) {}

    public record ProjectRow(Long id, String title, int progress, int people) {}

    public record ProjectDetail(Long id, String title, int progress, List<Ref> people) {}

    public record Leave(Long id, Ref employee, String reason, LocalDate start, LocalDate end, int days, LeaveStatus status) {}

    public record Attendance(Long id, Ref employee, LocalDate date, LocalTime in, LocalTime out, float hours) {
        /** Clocked in on an earlier day and never out. */
        public boolean leftOpen() { return in != null && out == null && date.isBefore(LocalDate.now()); }
        /** Closed on the day after it started: a shift that ran past midnight. */
        public boolean endsNextDay() { return in != null && out != null && !out.isAfter(in); }
    }

    /**
     * Where someone stands today. in == null: not clocked in; out == null: still working. With no shift today,
     * openFrom and openIn describe a shift from an earlier day that was never closed.
     */
    public record Today(LocalDate date, LocalTime in, LocalTime out, float hours, LocalDate openFrom, LocalTime openIn) {
        public boolean leftOpen() { return openFrom != null; }
        /** The open shift from an earlier day is recent enough for Clock out to end it, such as a night shift. */
        public boolean clockOutEndsIt() {
            return openFrom != null && openFrom.atTime(openIn).isAfter(java.time.LocalDateTime.now().minus(cems.models.AttendanceRecord.CLOCK_OUT_WINDOW));
        }
        public boolean notStarted() { return in == null && openFrom == null; }
        public boolean working() { return in != null && out == null; }
        public boolean finished() { return out != null; }
    }

    /** issuedOn is null on slips made before that column existed. */
    public record Slip(Long id, Ref employee, String period, LocalDate issuedOn, double basicPay, double tax, double netPay) {}

    public record TeamMember(Person person, Today today, LocalDate onLeaveUntil) {}

    public record TeamMemberDetail(Person person, Today today, List<Attendance> attendance, List<Leave> leave, List<ProjectRow> projects) {}

    public record AdminDashboard(int people, int managers, int departments, List<Person> withoutDepartment,
                                 List<Leave> pendingLeave, List<Attendance> today, List<DepartmentRow> departmentRows,
                                 List<ProjectRow> projects) {}

    public record EmployeeDashboard(Person person, Today today, List<ProjectRow> projects, List<Leave> recentLeave, Slip latestSlip) {}
}
