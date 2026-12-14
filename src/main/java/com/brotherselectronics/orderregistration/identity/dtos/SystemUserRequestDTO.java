package com.brotherselectronics.orderregistration.identity.dtos;

import com.brotherselectronics.orderregistration.identity.Role;
import com.brotherselectronics.orderregistration.identity.validation.MaxBytes;
import lombok.Data;

import java.util.Set;

@Data
public class SystemUserRequestDTO {
    /** BCrypt refuses to encode more than 72 bytes. */
    @MaxBytes(72)
    private String password;
    private Set<Role> authorities;
    private boolean accountNonExpired;
    private boolean accountNonLocked;
    private boolean credentialsNonExpired;
    private boolean enabled;
}