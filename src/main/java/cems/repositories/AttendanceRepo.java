package cems.repositories;

import cems.models.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface AttendanceRepo extends JpaRepository<AttendanceRecord, Long> {
    @Query("select a from AttendanceRecord a join fetch a.employee order by a.date desc, a.timeIn desc")
    List<AttendanceRecord> findLog();

    @Query("select a from AttendanceRecord a join fetch a.employee where a.date = :date order by a.timeIn")
    List<AttendanceRecord> findByDate(LocalDate date);

    @Query("select a from AttendanceRecord a join fetch a.employee e where e.id = :employeeId order by a.date desc")
    List<AttendanceRecord> findByEmployee(Long employeeId);

    @Query("select a from AttendanceRecord a where a.employee.id = :employeeId and a.date = :date order by a.recordId")
    List<AttendanceRecord> findForDay(Long employeeId, LocalDate date);
}
