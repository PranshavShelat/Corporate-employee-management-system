package cems.services;

import cems.dto.Views.*;
import cems.models.Role;
import cems.repositories.AttendanceRepo;
import cems.repositories.EmployeeRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** Gathers what each role sees first. All the rules stay in the feature services it calls. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {
    private final EmployeeService employeeService;
    private final DepartmentService departmentService;
    private final ProjectService projectService;
    private final LeaveService leaveService;
    private final AttendanceService attendanceService;
    private final PayrollService payrollService;
    private final AttendanceRepo attendance;
    private final EmployeeRepo employees;
    private final ViewMapper map;

    @PreAuthorize("hasRole('ADMIN')")
    public AdminDashboard forAdmin() {
        List<Person> people = employeeService.roster();
        List<DepartmentRow> departments = departmentService.list();
        return new AdminDashboard(people.size(), (int) people.stream().filter(p -> p.role() == Role.MANAGER).count(),
                departments.size(), people.stream().filter(p -> p.department() == null).toList(), leaveService.pending(),
                attendance.findByDate(LocalDate.now()).stream().map(map::attendance).toList(), departments, projectService.list());
    }

    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER') and #employeeId == authentication.principal.id")
    public EmployeeDashboard forEmployee(Long employeeId) {
        Person person = map.person(employees.findById(employeeId).orElseThrow(() -> new NotFoundException("Person")));
        return new EmployeeDashboard(person, attendanceService.today(employeeId), projectService.assignedTo(employeeId),
                leaveService.history(employeeId).stream().sorted(Comparator.comparing(Leave::id).reversed()).limit(4).toList(), payrollService.of(employeeId).stream().findFirst().orElse(null));
    }
}
