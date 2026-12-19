package cems.forms;

import cems.models.Project;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProjectForm {
    @NotBlank(message = "Enter a title.")
    @Size(max = Project.MAX_TITLE, message = "Use at most 150 characters.")
    private String title;
}
