package cems.repositories;

import cems.models.Employee;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/** Employees and managers. Administrators are a separate type and never appear here. */
public interface EmployeeRepo extends JpaRepository<Employee, Long> {
    @Query("select e from Employee e left join fetch e.department order by e.name, e.id")
    List<Employee> findRoster();

    @Query("select e from Employee e left join fetch e.department d where d.id = :departmentId order by e.name, e.id")
    List<Employee> findByDepartment(Long departmentId);

    @Query("select e from Employee e join fetch e.department d where e.id = :id and d.id = :departmentId")
    Optional<Employee> findInDepartment(Long id, Long departmentId);

    @Query("select e from Employee e join e.projects p where p.id = :projectId order by e.name, e.id")
    List<Employee> findByProject(Long projectId);

    /** Locks the row, so leave and attendance changes for one person happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Employee e where e.id = :id")
    Optional<Employee> findForUpdate(Long id);
}
