package cems.repositories;

import cems.models.LeaveRequest;
import cems.models.LeaveStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface LeaveRepo extends JpaRepository<LeaveRequest, Long> {
    @Query("select l from LeaveRequest l join fetch l.employee where l.status = :status order by l.startDate, l.id")
    List<LeaveRequest> findByStatus(LeaveStatus status);

    @Query("select l from LeaveRequest l join fetch l.employee where l.status <> :status order by l.id desc")
    List<LeaveRequest> findAllExcept(LeaveStatus status);

    @Query("select l from LeaveRequest l join fetch l.employee e where e.id = :employeeId order by l.startDate desc, l.id desc")
    List<LeaveRequest> findByEmployee(Long employeeId);

    /** Locks the row: of two simultaneous decisions, the second waits and then sees the first. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from LeaveRequest l where l.id = :id")
    Optional<LeaveRequest> findForUpdate(Long id);
}
