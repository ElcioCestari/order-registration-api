package com.brotherselectronics.orderregistration.identity.security;

import com.brotherselectronics.orderregistration.identity.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoleAuthoritiesTest {

    @ParameterizedTest
    @EnumSource(Role.class)
    void toAuthority_usesTheRoleNameAsAuthority(Role role) {
        assertThat(RoleAuthorities.toAuthority(role).getAuthority()).isEqualTo(role.name());
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void toRole_isTheInverseOfToAuthority(Role role) {
        assertThat(RoleAuthorities.toRole(RoleAuthorities.toAuthority(role))).isEqualTo(role);
    }

    @Test
    void toRole_whenAuthorityIsUnknown_thenThrows() {
        var unknown = new SimpleGrantedAuthority("ROLE_ANONYMOUS");

        assertThatThrownBy(() -> RoleAuthorities.toRole(unknown)).isInstanceOf(IllegalArgumentException.class);
    }
}
