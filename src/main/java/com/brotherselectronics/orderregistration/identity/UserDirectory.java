package com.brotherselectronics.orderregistration.identity;

import java.util.Optional;

/** What other modules may ask about users. */
public interface UserDirectory {

    /** The id of the user who logged in with {@code username}; empty when there is none. */
    Optional<String> findIdByUsername(String username);
}
