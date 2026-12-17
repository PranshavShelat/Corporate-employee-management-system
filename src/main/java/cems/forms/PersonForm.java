package cems.forms;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PersonForm {
    @NotBlank(message = "Enter a name.")
    @Size(max = 100, message = "Use at most 100 characters.")
    private String name;
    private String username;
    private Long departmentId;
}
