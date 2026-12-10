/**
 * Ordering: customer orders. Prices products through the catalog, finds the customer through identity and
 * reserves stock through inventory, using their public APIs only. Offers {@link OrderPayments} so that the
 * payment can finish an order as paid or refused.
 */
@ApplicationModule(allowedDependencies = {"catalog", "identity", "inventory", "shared :: domain",
    "shared :: exceptions"})
package com.brotherselectronics.orderregistration.ordering;

import org.springframework.modulith.ApplicationModule;
