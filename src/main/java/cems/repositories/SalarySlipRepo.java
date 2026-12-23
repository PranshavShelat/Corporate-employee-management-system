package cems.repositories;

import cems.models.SalarySlip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SalarySlipRepo extends JpaRepository<SalarySlip, Long> {
    @Query("select s from SalarySlip s join fetch s.employee order by s.id desc")
    List<SalarySlip> findAllNewestFirst();

    @Query("select s from SalarySlip s join fetch s.employee e where e.id = :employeeId order by s.id desc")
    List<SalarySlip> findByEmployee(Long employeeId);

    boolean existsByEmployeeIdAndIssuedOnBetween(Long employeeId, java.time.LocalDate first, java.time.LocalDate last);
}
