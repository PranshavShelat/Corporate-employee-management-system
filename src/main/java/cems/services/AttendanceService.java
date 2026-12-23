package cems.services;

import cems.dto.Views.Attendance;
import cems.dto.Views.Today;
import cems.models.AttendanceRecord;
import cems.models.Employee;
import cems.repositories.AttendanceRepo;
import cems.repositories.EmployeeRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AttendanceService {
    private static final String SELF = "hasAnyRole('EMPLOYEE', 'MANAGER') and #employeeId == authentication.principal.id";
    private final AttendanceRepo attendance;
    private final EmployeeRepo employees;
    private final ViewMapper map;

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<Attendance> log() {
        return attendance.findLog().stream().map(map::attendance).toList();
    }

    @PreAuthorize(SELF)
    @Transactional(readOnly = true)
    public List<Attendance> history(Long employeeId) {
        return attendance.findByEmployee(employeeId).stream().map(map::attendance).toList();
    }

    @PreAuthorize(SELF)
    @Transactional(readOnly = true)
    public Today today(Long employeeId) {
        LocalDate date = LocalDate.now();
        return map.today(attendance.findForDay(employeeId, date), attendance.findOpenBefore(employeeId, date), date);
    }

    /**
     * Returns false if today already has a clock-in. A shift still open from an earlier day has to be closed first.
     * The row lock stops a double click making two.
     */
    @PreAuthorize(SELF)
    public boolean clockIn(Long employeeId) {
        Employee employee = employees.findForUpdate(employeeId).orElseThrow(() -> new NotFoundException("Person"));
        LocalDate date = LocalDate.now();
        if (!attendance.findForDay(employeeId, date).isEmpty()) return false;
        attendance.findOpenBefore(employeeId, date).ifPresent(open -> {
            throw new RuleViolation("shift", "Your shift from " + Dates.day(open.getDate()) + " is still open. Clock out of it first, then clock in.");
        });
        AttendanceRecord record = new AttendanceRecord();
        record.setEmployee(employee);
        record.setDate(date);
        record.setTimeIn(LocalTime.now());
        attendance.save(record);
        return true;
    }

    /**
     * Closes the person's most recent open shift, whatever day it started, and returns that day.
     * Returns null if there is nothing to clock out of.
     */
    @PreAuthorize(SELF)
    public LocalDate clockOut(Long employeeId) {
        employees.findForUpdate(employeeId).orElseThrow(() -> new NotFoundException("Person"));
        List<AttendanceRecord> open = attendance.findOpen(employeeId);
        if (open.isEmpty()) return null;
        open.get(0).close(LocalDateTime.now());
        return open.get(0).getDate();
    }

    /**
     * Closes a shift someone left open on an earlier day, at the moment they left: on that day, or later for a shift
     * that ran past midnight. Returns false if it was already closed. The person's row is locked first, as for
     * clocking in and out, so this can't race their own clock-out.
     */
    @PreAuthorize("hasRole('ADMIN')")
    public boolean closeShift(Long recordId, LocalDate leftOn, LocalTime timeOut) {
        Long employeeId = attendance.findEmployeeId(recordId).orElseThrow(() -> new NotFoundException("Shift"));
        employees.findForUpdate(employeeId);
        AttendanceRecord shift = attendance.findForUpdate(recordId).orElseThrow(() -> new NotFoundException("Shift"));
        if (shift.getTimeIn() == null || shift.getTimeOut() != null) return false;
        if (!shift.getDate().isBefore(LocalDate.now())) {
            throw new RuleViolation("timeOut", "Today's shift is still running. The person clocks out of it themselves.");
        }
        shift.close(checkedEnd(shift, leftOn, timeOut));
        return true;
    }

    /** The longest a shift can run. */
    static final Duration LONGEST_SHIFT = Duration.ofHours(24);

    /** When a shift left open ended, as entered: after it started, at most 24 hours later, and not in the future. */
    static LocalDateTime checkedEnd(AttendanceRecord shift, LocalDate leftOn, LocalTime timeOut) {
        LocalDateTime start = shift.getDate().atTime(shift.getTimeIn());
        LocalDateTime end = (leftOn == null ? shift.getDate() : leftOn).atTime(timeOut);
        if (!end.isAfter(start)) {
            throw new RuleViolation("timeOut", "Enter a time after they clocked in, at " + Dates.time(shift.getTimeIn()) + " on " + Dates.day(shift.getDate()) + ".");
        }
        LocalDateTime latest = start.plus(LONGEST_SHIFT);
        if (end.isAfter(latest)) {
            throw new RuleViolation("timeOut", "A shift can last at most 24 hours. Enter a time up to " + Dates.time(latest.toLocalTime()) + " on " + Dates.day(latest.toLocalDate()) + ".");
        }
        if (end.isAfter(LocalDateTime.now())) throw new RuleViolation("timeOut", "That time hasn't come yet. Enter when they left.");
        return end;
    }
}
