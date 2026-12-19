package cems.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class Project implements Cloneable {
    /** The longest title the project form accepts. */
    public static final int MAX_TITLE = 150;
    private static final String CLONE_SUFFIX = " (Clone)";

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
            cloned.title = cloneTitle(this.title);
            return cloned;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    /** "Title (Clone)", never "(Clone) (Clone)", cut with an ellipsis so it still fits MAX_TITLE. */
    static String cloneTitle(String title) {
        String base = title == null ? "" : title.strip();
        while (base.endsWith(CLONE_SUFFIX.strip())) base = base.substring(0, base.length() - CLONE_SUFFIX.strip().length()).stripTrailing();
        int room = MAX_TITLE - CLONE_SUFFIX.length();
        if (base.length() > room) {
            int cut = room - 1; // one character for the ellipsis
            if (Character.isHighSurrogate(base.charAt(cut - 1))) cut--;
            base = base.substring(0, cut).stripTrailing() + "\u2026";
        }
        return base + CLONE_SUFFIX;
    }
}
