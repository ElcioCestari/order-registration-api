package com.brotherselectronics.orderregistration.identity.security;

import com.brotherselectronics.orderregistration.identity.Role;
import lombok.NonNull;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Converts between the {@link Role} domain concept and Spring Security authorities, so that Role itself
 * does not depend on the security framework.
 */
public final class RoleAuthorities {

    private RoleAuthorities() {
    }

    public static SimpleGrantedAuthority toAuthority(@NonNull Role role) {
        return new SimpleGrantedAuthority(role.name());
    }

    /**
     * Returns the {@link Role} whose name is the given authority.
     *
     * @throws IllegalArgumentException if the authority does not match any {@link Role}
     */
    public static Role toRole(@NonNull GrantedAuthority authority) {
        return Role.valueOf(authority.getAuthority());
    }
}
