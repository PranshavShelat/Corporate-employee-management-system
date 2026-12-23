package cems.services;

import cems.dto.Views.Slip;
import cems.models.Employee;
import cems.models.SalarySlip;
import cems.patterns.TaxStrategy;
import cems.repositories.EmployeeRepo;
import cems.repositories.SalarySlipRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PayrollService {
    private final SalarySlipRepo slips;
    private final EmployeeRepo employees;
    private final TaxStrategy taxStrategy; // STRATEGY: payroll only knows the interface
    private final ViewMapper map;

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<Slip> all() {
        return slips.findAllNewestFirst().stream().map(map::slip).toList();
    }

    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER') and #employeeId == authentication.principal.id")
    @Transactional(readOnly = true)
    public List<Slip> of(Long employeeId) {
        return slips.findByEmployee(employeeId).stream().map(map::slip).toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public Slip generate(Long employeeId, BigDecimal basicPay) {
        // The row lock makes a double click or a second administrator wait, then see the first slip.
        Employee employee = employees.findForUpdate(employeeId)
                .orElseThrow(() -> new RuleViolation("employeeId", "That person no longer exists."));
        YearMonth month = YearMonth.now();
        if (slips.existsByEmployeeIdAndIssuedOnBetween(employeeId, month.atDay(1), month.atEndOfMonth())) {
            throw new RuleViolation("employeeId", employee.getName() + " already has a payslip for "
                    + month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)) + ".");
        }
        SalarySlip slip = new SalarySlip.Builder().withEmployee(employee).withBasicPay(basicPay.doubleValue()).build();
        slip.generate(taxStrategy);
        return map.slip(slips.save(slip));
    }
}
