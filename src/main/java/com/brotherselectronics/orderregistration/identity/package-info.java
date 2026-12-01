/**
 * Identity: users, profiles and authentication. Public API: {@link Role} and {@link UserDirectory}.
 */
@ApplicationModule(allowedDependencies = {"shared :: domain", "shared :: exceptions"})
package com.brotherselectronics.orderregistration.identity;

import org.springframework.modulith.ApplicationModule;
