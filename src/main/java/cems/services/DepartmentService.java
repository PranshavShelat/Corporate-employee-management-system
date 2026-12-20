package cems.services;

import cems.dto.Views.DepartmentDetail;
import cems.dto.Views.DepartmentRow;
import cems.models.*;
import cems.repositories.DepartmentRepo;
import cems.repositories.EmployeeRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class DepartmentService {
    private final DepartmentRepo departments;
    private final EmployeeRepo employees;
    private final ViewMapper map;

    @Transactional(readOnly = true)
    public List<DepartmentRow> list() {
        Map<Long, List<Employee>> members = employees.findRoster().stream()
                .filter(e -> e.getDepartment() != null)
                .collect(Collectors.groupingBy(e -> e.getDepartment().getId()));
        return departments.findAllByOrderByDeptName().stream().map(d -> {
            List<Employee> people = members.getOrDefault(d.getId(), List.of());
            List<String> managers = people.stream().filter(e -> e.getRole() == Role.MANAGER).map(Employee::getName).toList();
            return new DepartmentRow(d.getId(), d.getDeptName(), d.getLocation(), people.size(), managers);
        }).toList();
    }

    @Transactional(readOnly = true)
    public DepartmentDetail get(Long id) {
        Department d = require(id);
        return new DepartmentDetail(d.getId(), d.getDeptName(), d.getLocation(),
                employees.findByDepartment(id).stream().map(map::person).toList());
    }

    /**
     * Names are compared by the database with the column's collation, which is also what the unique index uses, so
     * the check and the index agree. On MySQL's default utf8mb4_0900_ai_ci that ignores case and accents: "Legal",
     * "legal" and "Légal" are one name. This is deliberate; the database collation is left as it is.
     */
    public void create(String name, String location) {
        if (departments.existsByDeptNameIgnoreCase(name.trim())) throw nameTaken();
        Department d = new Department();
        d.setDeptName(name.trim());
        d.setLocation(location.trim());
        try {
            departments.saveAndFlush(d);
        } catch (DataIntegrityViolationException e) {
            throw nameTaken(); // the unique index caught two admins adding the same name at the same moment
        }
    }

    /** Members stay in the system without a department. */
    public void delete(Long id) {
        Department d = require(id);
        employees.findByDepartment(id).forEach(e -> e.setDepartment(null));
        departments.delete(d);
    }

    private static RuleViolation nameTaken() {
        return new RuleViolation("name", "There is already a department with that name.");
    }

    private Department require(Long id) {
        return departments.findById(id).orElseThrow(() -> new NotFoundException("Department"));
    }
}
