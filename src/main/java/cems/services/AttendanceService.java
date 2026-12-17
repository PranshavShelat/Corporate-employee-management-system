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

import java.time.LocalDate;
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
        return map.today(attendance.findForDay(employeeId, date), date);
    }

    /** Returns false if today already has a clock-in. The row lock stops a double click making two. */
    @PreAuthorize(SELF)
    public boolean clockIn(Long employeeId) {
        Employee employee = employees.findForUpdate(employeeId).orElseThrow(() -> new NotFoundException("Person"));
        LocalDate date = LocalDate.now();
        if (!attendance.findForDay(employeeId, date).isEmpty()) return false;
        AttendanceRecord record = new AttendanceRecord();
        record.setEmployee(employee);
        record.setDate(date);
        record.setTimeIn(LocalTime.now());
        attendance.save(record);
        return true;
    }

    /** Returns false if there is nothing to clock out of. */
    @PreAuthorize(SELF)
    public boolean clockOut(Long employeeId) {
        employees.findForUpdate(employeeId).orElseThrow(() -> new NotFoundException("Person"));
        List<AttendanceRecord> today = attendance.findForDay(employeeId, LocalDate.now());
        if (today.isEmpty() || today.get(0).getTimeOut() != null) return false;
        today.get(0).setTimeOut(LocalTime.now());
        today.get(0).calculateHours();
        return true;
    }
}
