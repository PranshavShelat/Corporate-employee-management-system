package cems.forms;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalTime;

@Getter
@Setter
public class CloseShiftForm {
    @NotNull(message = "Enter the time they left, such as 17:30.")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime timeOut;
}
