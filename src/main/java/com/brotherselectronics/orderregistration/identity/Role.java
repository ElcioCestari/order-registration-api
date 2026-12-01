package com.brotherselectronics.orderregistration.identity;

/**
 * Access profile of a user. Public contract of the identity module: other modules refer to profiles
 * through this enum only. Its {@link #name()} is the authority string Spring Security checks; the
 * conversion to Spring Security types lives inside identity.
 */
public enum Role {

    ADMIN,
    STAFF,
    CUSTOMER,
    GUEST

}
