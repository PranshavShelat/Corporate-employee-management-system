package cems.repositories;

import cems.models.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProjectRepo extends JpaRepository<Project, Long> {
    List<Project> findAllByOrderByTitleAscIdAsc();

    @Query("select p from Employee e join e.projects p where e.id = :employeeId order by p.title, p.id")
    List<Project> findAssignedTo(Long employeeId);

    /** Pairs of project id and number of people on it. */
    @Query("select p.id, count(e) from Employee e join e.projects p group by p.id")
    List<Object[]> countPeople();

    /** The project only if this employee is on it. */
    @Query("select p from Employee e join e.projects p where e.id = :employeeId and p.id = :projectId")
    Optional<Project> findAssigned(Long projectId, Long employeeId);
}
