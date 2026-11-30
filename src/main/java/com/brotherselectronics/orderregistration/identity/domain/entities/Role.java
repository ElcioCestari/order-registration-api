package com.brotherselectronics.orderregistration.identity.domain.entities;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;

@AllArgsConstructor
@Getter
public enum Role implements GrantedAuthority {

    ADMIN("ADMIN"),
    STAFF("STAFF"),
    CUSTOMER("CUSTOMER"),
    GUEST("GUEST");

    private final String authority;

}
