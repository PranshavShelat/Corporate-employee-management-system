package cems.models;

import cems.patterns.TaxStrategy;
import jakarta.persistence.*;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Entity
@Getter
public class SalarySlip {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String month;
    private double basicPay;
    private double tax;
    private double netPay;

    /** Null on slips made before this column existed. */
    private LocalDate issuedOn;

    @ManyToOne(fetch = FetchType.LAZY)
    private Employee employee;

    protected SalarySlip() {
    }

    // STRATEGY PATTERN: the tax rule is passed in; the slip only applies it.
    /** Tax is rounded to the cent, and net pay is basic minus that, so the three amounts shown always add up. */
    public void generate(TaxStrategy strategy) {
        BigDecimal basic = BigDecimal.valueOf(this.basicPay);
        BigDecimal rounded = BigDecimal.valueOf(strategy.calculateTax(this.basicPay)).setScale(2, RoundingMode.HALF_UP);
        this.tax = rounded.doubleValue();
        this.netPay = basic.subtract(rounded).doubleValue();
    }

    // BUILDER PATTERN: collects the parts, fills in the period and refuses an incomplete slip.
    public static class Builder {
        private Employee employee;
        private double basicPay;
        private LocalDate issuedOn = LocalDate.now();

        public Builder withEmployee(Employee employee) {
            this.employee = employee;
            return this;
        }

        public Builder withBasicPay(double basicPay) {
            this.basicPay = basicPay;
            return this;
        }

        public Builder issuedOn(LocalDate date) {
            this.issuedOn = date;
            return this;
        }

        public SalarySlip build() {
            if (employee == null) throw new IllegalStateException("A salary slip needs an employee");
            if (!(basicPay > 0)) throw new IllegalStateException("A salary slip needs a positive basic pay");
            SalarySlip slip = new SalarySlip();
            slip.employee = employee;
            slip.basicPay = basicPay;
            slip.issuedOn = issuedOn;
            slip.month = issuedOn.getMonth().toString();
            return slip;
        }
    }
}
