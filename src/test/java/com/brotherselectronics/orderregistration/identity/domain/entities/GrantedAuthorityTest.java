package com.brotherselectronics.orderregistration.identity.domain.entities;

import com.brotherselectronics.orderregistration.identity.domain.entities.GrantedAuthority;
import com.brotherselectronics.orderregistration.identity.domain.entities.Role;
import org.junit.jupiter.api.Test;

import static com.brotherselectronics.orderregistration.identity.domain.entities.GrantedAuthority.ADMIN;
import static com.brotherselectronics.orderregistration.identity.domain.entities.GrantedAuthority.CUSTOMER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GrantedAuthorityTest {

    @Test
    void getRole() {
        String adminRole = ADMIN.getAuthority().getAuthority();
        String userRole = CUSTOMER.getAuthority().getAuthority();

        assertEquals(adminRole, Role.ADMIN.getAuthority());
        assertEquals(userRole, Role.CUSTOMER.getAuthority());
    }

    @Test
    void values() {
        GrantedAuthority[] authorities = GrantedAuthority.values();
        assertEquals(2, authorities.length);
    }

    @Test
    void valueOf() {
        GrantedAuthority admin = GrantedAuthority.valueOf("ADMIN");
        assertNotNull(admin);
        GrantedAuthority user = GrantedAuthority.valueOf("CUSTOMER");
        assertNotNull(user);
    }
}