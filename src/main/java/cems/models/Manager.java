package cems.models;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.Setter;

@Entity
@DiscriminatorValue("MANAGER")
@Getter
@Setter
public class Manager extends Employee {
    private int teamSize;

    // GRASP POLYMORPHISM: a Manager stands in for an Employee everywhere, with a different role.
    @Override
    public Role getRole() {
        return Role.MANAGER;
    }
}
