package cems.forms;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectForm {
    @NotBlank(message = "Enter a title.")
    @Size(max = 150, message = "Use at most 150 characters.")
    private String title;
}
