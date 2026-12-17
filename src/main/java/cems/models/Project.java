package cems.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class Project implements Cloneable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;
    private int progressPercent;

    // PROTOTYPE PATTERN: a new project can start as a copy of an existing one.
    @Override
    public Project clone() {
        try {
            Project cloned = (Project) super.clone();
            cloned.id = null;             // a new row, not an update of the original
            cloned.progressPercent = 0;   // the new team starts from zero
            cloned.title = this.title + " (Clone)";
            return cloned;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
