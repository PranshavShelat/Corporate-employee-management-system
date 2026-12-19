package cems.forms;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class PayrollForm {
    @NotNull(message = "Choose a person.")
    private Long employeeId;
    @NotNull(message = "Enter the basic pay.")
    @DecimalMin(value = "0.01", message = "Enter an amount above zero.")
    @DecimalMax(value = "10000000", message = "Enter an amount up to 10,000,000.")
    @Digits(integer = 9, fraction = 2, message = "Enter an amount with at most two decimal places, such as 2500.50.")
    private BigDecimal basicPay;
}
