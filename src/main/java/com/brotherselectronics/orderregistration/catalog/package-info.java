/**
 * Catalog: products and categories. Public API: {@link ProductCatalog} and {@link ProductSnapshot}.
 */
@ApplicationModule(allowedDependencies = {"shared :: domain", "shared :: exceptions"})
package com.brotherselectronics.orderregistration.catalog;

import org.springframework.modulith.ApplicationModule;
