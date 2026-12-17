package cems.repositories;

import cems.models.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DepartmentRepo extends JpaRepository<Department, Long> {
    List<Department> findAllByOrderByDeptName();

    boolean existsByDeptNameIgnoreCase(String deptName);
}
