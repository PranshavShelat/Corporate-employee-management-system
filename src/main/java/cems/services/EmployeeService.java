package cems.services;

import cems.dto.Views.Person;
import cems.models.*;
import cems.patterns.UserFactory;
import cems.repositories.*;
import cems.security.PasswordPolicy;
import cems.security.SessionControl;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Managing people: an administrator's job. */
@Service
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class EmployeeService {
    private final EmployeeRepo employees;
    private final UserRepo users;
    private final DepartmentRepo departments;
    private final ProjectRepo projects;
    private final UserFactory userFactory;
    private final PasswordEncoder encoder;
    private final SessionControl sessions;
    private final ViewMapper map;

    @Transactional(readOnly = true)
    public List<Person> roster() {
        return employees.findRoster().stream().map(map::person).toList();
    }

    @Transactional(readOnly = true)
    public Person get(Long id) {
        return map.person(require(id));
    }

    /** Everything wrong with a new person's role, username and password, by field, so the form can show it all at once. */
    @Transactional(readOnly = true)
    public Map<String, String> newPersonProblems(String username, String password, Role role) {
        Map<String, String> problems = new LinkedHashMap<>();
        if (role != Role.EMPLOYEE && role != Role.MANAGER) problems.put("role", "Choose Employee or Manager.");
        try {
            checkUsername(username, null);
        } catch (RuleViolation e) {
            problems.put(e.getField(), e.getMessage());
        }
        String weak = PasswordPolicy.problem(password, PasswordPolicy.MIN_LENGTH);
        if (weak != null) problems.put("password", weak);
        return problems;
    }

    public Long create(String name, String username, String password, Role role, Long departmentId) {
        Map<String, String> problems = newPersonProblems(username, password, role);
        if (!problems.isEmpty()) throw new RuleViolation(problems);
        String cleanUsername = checkUsername(username, null);

        Employee employee = (Employee) userFactory.createUser(role);
        employee.setName(name.trim());
        employee.setUsername(cleanUsername);
        employee.setPasswordHash(encoder.encode(password));
        employee.setDepartment(department(departmentId));
        return save(employee).getId();
    }

    public void update(Long id, String name, String username, Long departmentId) {
        Employee employee = require(id);
        // An unchanged username is left alone even if it predates today's rules.
        String current = employee.getUsername();
        String next = username != null && username.trim().equals(current) ? current : checkUsername(username, id);
        employee.setName(name.trim());
        employee.setUsername(next);
        employee.setDepartment(department(departmentId));
        save(employee);
    }

    public void resetPassword(Long id, String password) {
        Employee employee = require(id);
        String weak = PasswordPolicy.problem(password, PasswordPolicy.MIN_LENGTH);
        if (weak != null) throw new RuleViolation("newPassword", weak);
        employee.setPasswordHash(encoder.encode(password));
        sessions.endSessions(id);
    }

    public void delete(Long id) {
        employees.delete(require(id)); // leave, attendance and payslips go too (cascade)
        sessions.endSessions(id);
    }

    public void assignProject(Long id, Long projectId) {
        Employee employee = require(id);
        Project project = projects.findById(projectId).orElseThrow(() -> new RuleViolation("projectId", "That project no longer exists."));
        if (!employee.isAssignedTo(projectId)) employee.getProjects().add(project);
    }

    public void unassignProject(Long id, Long projectId) {
        require(id).getProjects().removeIf(p -> p.getId().equals(projectId));
    }

    private Employee require(Long id) {
        return employees.findById(id).orElseThrow(() -> new NotFoundException("Person"));
    }

    private Department department(Long id) {
        if (id == null) return null;
        return departments.findById(id).orElseThrow(() -> new RuleViolation("departmentId", "That department no longer exists."));
    }

    private String checkUsername(String username, Long ownId) {
        String clean = username == null ? "" : username.trim();
        if (!Usernames.isValid(clean)) throw new RuleViolation("username", "Use " + Usernames.RULE + ".");
        if (users.findAllByUsernameIgnoreCase(clean).stream().anyMatch(u -> !u.getId().equals(ownId))) throw taken();
        return clean;
    }

    /** The unique index catches two people claiming a username at the same moment. */
    private Employee save(Employee employee) {
        try {
            return employees.saveAndFlush(employee);
        } catch (DataIntegrityViolationException e) {
            throw taken();
        }
    }

    private static RuleViolation taken() {
        return new RuleViolation("username", "That username is taken.");
    }
}
