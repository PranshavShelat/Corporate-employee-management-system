package cems.forms;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProgressForm {
    @NotNull(message = "Enter a number from 0 to 100.")
    @Min(value = 0, message = "Enter a number from 0 to 100.")
    @Max(value = 100, message = "Enter a number from 0 to 100.")
    private Integer progress;
}
