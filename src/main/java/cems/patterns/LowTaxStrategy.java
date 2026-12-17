package cems.patterns;

import org.springframework.stereotype.Component;

/** The strategy payroll uses today: a flat 10%. */
@Component
public class LowTaxStrategy implements TaxStrategy {
    @Override
    public double calculateTax(double basicPay) {
        return basicPay * 0.10;
    }
}
