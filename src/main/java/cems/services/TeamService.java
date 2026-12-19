package cems.services;

import cems.dto.Views.*;
import cems.models.*;
import cems.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * A manager's read-only view of their own department. The department is looked up from the manager's record on
 * every call, never taken from the request, so moving a manager takes effect at once. Pay is not shown.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("hasRole('MANAGER') and #managerId == authentication.principal.id")
public class TeamService {
    private final EmployeeRepo employees;
    private final AttendanceRepo attendance;
    private final LeaveRepo leave;
    private final ProjectRepo projects;
    private final ViewMapper map;

    /** The manager's department, or null if they have none. */
    public Ref department(Long managerId) {
        Department d = departmentOf(managerId);
        return d == null ? null : new Ref(d.getId(), d.getDeptName());
    }

    public List<TeamMember> members(Long managerId) {
        Department d = departmentOf(managerId);
        if (d == null) return List.of();
        LocalDate today = LocalDate.now();
        return employees.findByDepartment(d.getId()).stream().map(e -> new TeamMember(map.person(e),
                map.today(attendance.findForDay(e.getId(), today), attendance.findOpenBefore(e.getId(), today), today), onLeaveUntil(e, today))).toList();
    }

    public TeamMemberDetail member(Long managerId, Long employeeId) {
        Department d = departmentOf(managerId);
        Employee e = d == null ? null : employees.findInDepartment(employeeId, d.getId()).orElse(null);
        if (e == null) throw new NotFoundException("Team member");
        LocalDate today = LocalDate.now();
        return new TeamMemberDetail(map.person(e), map.today(attendance.findForDay(employeeId, today), attendance.findOpenBefore(employeeId, today), today),
                attendance.findByEmployee(employeeId).stream().map(map::attendance).toList(),
                leave.findByEmployee(employeeId).stream().map(map::leave).toList(),
                map.projects(projects.findAssignedTo(employeeId)));
    }

    private Department departmentOf(Long managerId) {
        return employees.findById(managerId).orElseThrow(() -> new NotFoundException("Person")).getDepartment();
    }

    private LocalDate onLeaveUntil(Employee e, LocalDate today) {
        return leave.findByEmployee(e.getId()).stream()
                .filter(l -> l.getStatus() == LeaveStatus.APPROVED && l.overlaps(today, today))
                .map(LeaveRequest::getEndDate).findFirst().orElse(null);
    }
}
