/**
 * Application-wide Spring configuration (security, CORS, cache, MongoDB). Uses identity only for its {@link
 * com.brotherselectronics.orderregistration.identity.Role} profiles.
 */
@ApplicationModule(allowedDependencies = {"identity"})
package com.brotherselectronics.orderregistration.configs;

import org.springframework.modulith.ApplicationModule;
