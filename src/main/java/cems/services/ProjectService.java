package cems.services;

import cems.dto.Views.ProjectDetail;
import cems.dto.Views.ProjectRow;
import cems.models.Employee;
import cems.models.Project;
import cems.repositories.EmployeeRepo;
import cems.repositories.ProjectRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectService {
    private final ProjectRepo projects;
    private final EmployeeRepo employees;
    private final ViewMapper map;

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<ProjectRow> list() {
        return map.projects(projects.findAllByOrderByTitleAscIdAsc());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public ProjectDetail get(Long id) {
        Project p = require(id);
        return new ProjectDetail(p.getId(), p.getTitle(), p.getProgressPercent(), employees.findByProject(id).stream().map(map::ref).toList());
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Long create(String title) {
        Project p = new Project();
        p.setTitle(title.trim());
        return projects.save(p).getId();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void rename(Long id, String title) {
        require(id).setTitle(title.trim());
    }

    /** PROTOTYPE: the project makes its own copy; nobody is assigned to it yet. */
    @PreAuthorize("hasRole('ADMIN')")
    public Long copy(Long id) {
        return projects.save(require(id).clone()).getId();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void delete(Long id) {
        Project p = require(id);
        for (Employee e : employees.findByProject(id)) e.getProjects().removeIf(x -> x.getId().equals(id));
        projects.delete(p);
    }

    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER') and #employeeId == authentication.principal.id")
    @Transactional(readOnly = true)
    public List<ProjectRow> assignedTo(Long employeeId) {
        return map.projects(projects.findAssignedTo(employeeId));
    }

    /** Only someone on the project can report its progress. */
    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER') and #employeeId == authentication.principal.id")
    public void updateProgress(Long employeeId, Long projectId, int progress) {
        if (progress < 0 || progress > 100) throw new RuleViolation("progress", "Enter a number from 0 to 100.");
        projects.findAssigned(projectId, employeeId).orElseThrow(() -> new NotFoundException("Project")).setProgressPercent(progress);
    }

    private Project require(Long id) {
        return projects.findById(id).orElseThrow(() -> new NotFoundException("Project"));
    }
}
