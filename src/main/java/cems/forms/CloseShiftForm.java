package cems.forms;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
public class CloseShiftForm {
    /** The day they left: the shift's own day, or the next one for a shift that ran past midnight. Missing means the shift's day. */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate leftOn;
    @NotNull(message = "Enter the time they left, such as 17:30.")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime timeOut;
}
