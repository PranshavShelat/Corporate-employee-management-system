package cems.forms;

import cems.models.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NewPersonForm {
    @NotBlank(message = "Enter a name.")
    @Size(max = 100, message = "Use at most 100 characters.")
    private String name;
    private String username;
    private String password;
    @NotNull(message = "Choose a role.")
    private Role role = Role.EMPLOYEE;
    private Long departmentId;
}
