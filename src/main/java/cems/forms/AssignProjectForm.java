package cems.forms;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AssignProjectForm {
    @NotNull(message = "Choose a project.")
    private Long projectId;
}
