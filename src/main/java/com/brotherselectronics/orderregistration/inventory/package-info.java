/**
 * Inventory: how many units of each product exist (physical), are held for orders (reserved) and can still be
 * sold (available). Checks products through the catalog public API only.
 */
@ApplicationModule(allowedDependencies = {"catalog", "shared :: exceptions"})
package com.brotherselectronics.orderregistration.inventory;

import org.springframework.modulith.ApplicationModule;
