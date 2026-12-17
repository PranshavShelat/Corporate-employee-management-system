package cems.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Anyone who can sign in. SINGLE_TABLE puts every account in one "users" table; the user_type
 * column tells the subtypes apart and is the only source of a person's role.
 */
@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_username", columnNames = "username"))
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "user_type")
@Getter
@Setter
public abstract class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;
    private String name;

    /** BCrypt hash. Null means the account can't sign in until an administrator sets a password. */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    /** GRASP POLYMORPHISM: each subtype knows its own role, so a stored string can't grant one. */
    public abstract Role getRole();
}
