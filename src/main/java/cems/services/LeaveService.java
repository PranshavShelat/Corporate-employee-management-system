package cems.services;

import cems.dto.Views.Leave;
import cems.models.Employee;
import cems.models.LeaveRequest;
import cems.models.LeaveStatus;
import cems.repositories.EmployeeRepo;
import cems.repositories.LeaveRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class LeaveService {
    private static final String SELF = "hasAnyRole('EMPLOYEE', 'MANAGER') and #employeeId == authentication.principal.id";
    /** Leave can start up to 30 days back, to record time already taken, and end up to 365 days from today. */
    public static final Window WINDOW = new Window(30, 365);
    private final LeaveRepo leave;
    private final EmployeeRepo employees;
    private final ViewMapper map;

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<Leave> pending() {
        return leave.findByStatus(LeaveStatus.PENDING).stream().map(map::leave).toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<Leave> decided() {
        return leave.findAllExcept(LeaveStatus.PENDING).stream().map(map::leave).toList();
    }

    @PreAuthorize(SELF)
    @Transactional(readOnly = true)
    public List<Leave> history(Long employeeId) {
        return leave.findByEmployee(employeeId).stream().map(map::leave).toList();
    }

    /** Days leave the balance when the request is made and come back only if it is rejected. */
    @PreAuthorize(SELF)
    public void apply(Long employeeId, String reason, LocalDate start, LocalDate end) {
        LocalDate today = LocalDate.now();
        if (start.isBefore(today.minusDays(WINDOW.daysBack()))) {
            throw new RuleViolation("startDate", "The first day can be at most " + WINDOW.daysBack() + " days ago.");
        }
        if (start.isAfter(today.plusDays(WINDOW.daysAhead()))) {
            throw new RuleViolation("startDate", "Leave can be requested at most " + WINDOW.daysAhead() + " days ahead.");
        }
        if (end.isAfter(today.plusDays(WINDOW.daysAhead()))) {
            throw new RuleViolation("endDate", "Leave can be requested at most " + WINDOW.daysAhead() + " days ahead.");
        }
        Employee employee = employees.findForUpdate(employeeId).orElseThrow(() -> new NotFoundException("Person"));
        if (end.isBefore(start)) throw new RuleViolation("endDate", "The end date can't be before the start date.");
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > employee.getLeaveBalance()) {
            throw new RuleViolation("endDate", "That is " + days + (days == 1 ? " day" : " days") + ", and you have " + employee.getLeaveBalance() + " left.");
        }
        boolean clash = leave.findByEmployee(employeeId).stream()
                .anyMatch(l -> l.holdsDays() && l.overlaps(start, end));
        if (clash) throw new RuleViolation("startDate", "These dates overlap a request you already have.");
        leave.save(employee.createLeaveRequest(reason.trim(), start, end));
    }

    /** How far back and ahead of today leave dates may fall. */
    public record Window(int daysBack, int daysAhead) {
    }

    /**
     * The person withdraws their own pending request and gets the days back. Returns false if it was already decided
     * or cancelled. Locks the request row first, as decide does, so a cancellation and a decision can't both happen.
     */
    @PreAuthorize(SELF)
    public boolean cancel(Long employeeId, Long leaveId) {
        LeaveRequest request = leave.findForUpdate(leaveId).filter(l -> l.getEmployee().getId().equals(employeeId))
                .orElseThrow(() -> new NotFoundException("Leave request"));
        if (request.getStatus() != LeaveStatus.PENDING) return false;
        employees.findForUpdate(employeeId); // the balance is about to change
        request.cancel();
        return true;
    }

    /**
     * Approves or rejects a pending request. Returns false if it was already decided, in which case nothing changes:
     * the request row is locked first, so even two simultaneous rejections refund the days once.
     */
    @PreAuthorize("hasRole('ADMIN')")
    public boolean decide(Long leaveId, LeaveStatus decision) {
        if (decision != LeaveStatus.APPROVED && decision != LeaveStatus.REJECTED) {
            throw new IllegalArgumentException("A decision is APPROVED or REJECTED");
        }
        LeaveRequest request = leave.findForUpdate(leaveId).orElseThrow(() -> new NotFoundException("Leave request"));
        if (request.getStatus() != LeaveStatus.PENDING) return false;
        if (decision == LeaveStatus.APPROVED) {
            request.approve();
        } else {
            employees.findForUpdate(request.getEmployee().getId()); // the balance is about to change
            request.reject();
        }
        return true;
    }
}
