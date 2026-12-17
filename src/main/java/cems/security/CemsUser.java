package cems.security;

import cems.models.Role;
import cems.models.User;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * The signed-in person, as kept in the session: an id, a name and a role, not the entity.
 * Spring Security calls eraseCredentials() after sign-in, so the hash never stays in the session.
 */
public final class CemsUser implements UserDetails, CredentialsContainer {
    private final Long id;
    private final String username;
    private final String displayName;
    private final Role role;
    private String passwordHash;

    public CemsUser(User user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.displayName = user.getName() == null || user.getName().isBlank() ? user.getUsername() : user.getName();
        this.role = user.getRole();
        this.passwordHash = user.getPasswordHash() == null ? "" : user.getPasswordHash();
    }

    public Long getId() { return id; }
    public String getDisplayName() { return displayName; }
    public Role getRole() { return role; }

    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return passwordHash; }
    @Override public void eraseCredentials() { passwordHash = null; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }

    /** Same person, whichever session: lets SessionControl find every session of an account. */
    @Override public boolean equals(Object o) { return o instanceof CemsUser other && id.equals(other.id); }
    @Override public int hashCode() { return id.hashCode(); }
}
