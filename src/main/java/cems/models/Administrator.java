package cems.models;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Runs the system. Not an employee: has no department, leave, attendance or payslips. */
@Entity
@DiscriminatorValue("ADMIN")
public class Administrator extends User {
    @Override
    public Role getRole() {
        return Role.ADMIN;
    }
}
