package cems.repositories;

import cems.models.AttendanceRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepo extends JpaRepository<AttendanceRecord, Long> {
    @Query("select a from AttendanceRecord a join fetch a.employee order by a.date desc, a.timeIn desc")
    List<AttendanceRecord> findLog();

    @Query("select a from AttendanceRecord a join fetch a.employee where a.date = :date order by a.timeIn")
    List<AttendanceRecord> findByDate(LocalDate date);

    @Query("select a from AttendanceRecord a join fetch a.employee e where e.id = :employeeId order by a.date desc")
    List<AttendanceRecord> findByEmployee(Long employeeId);

    @Query("select a from AttendanceRecord a where a.employee.id = :employeeId and a.date = :date order by a.recordId")
    List<AttendanceRecord> findForDay(Long employeeId, LocalDate date);

    /** Shifts clocked in and not out, the most recent first. */
    @Query("select a from AttendanceRecord a where a.employee.id = :employeeId and a.timeIn is not null and a.timeOut is null order by a.date desc, a.recordId desc")
    List<AttendanceRecord> findOpen(Long employeeId);

    /** The most recent shift left open on a day before this one, if any. */
    default Optional<AttendanceRecord> findOpenBefore(Long employeeId, LocalDate date) {
        return findOpen(employeeId).stream().filter(a -> a.getDate().isBefore(date)).findFirst();
    }

    @Query("select a.employee.id from AttendanceRecord a where a.recordId = :id")
    Optional<Long> findEmployeeId(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AttendanceRecord a join fetch a.employee where a.recordId = :id")
    Optional<AttendanceRecord> findForUpdate(Long id);
}
