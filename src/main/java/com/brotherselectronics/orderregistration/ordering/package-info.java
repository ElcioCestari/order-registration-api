/**
 * Ordering: customer orders. Checks products and users through the catalog and identity public APIs only.
 */
@ApplicationModule(allowedDependencies = {"catalog", "identity", "shared :: domain", "shared :: exceptions"})
package com.brotherselectronics.orderregistration.ordering;

import org.springframework.modulith.ApplicationModule;
