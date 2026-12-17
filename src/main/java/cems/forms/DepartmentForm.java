package cems.forms;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DepartmentForm {
    @NotBlank(message = "Enter a department name.")
    @Size(max = 100, message = "Use at most 100 characters.")
    private String name;
    @NotBlank(message = "Enter a location.")
    @Size(max = 100, message = "Use at most 100 characters.")
    private String location;
}
