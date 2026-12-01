/**
 * Catalog: products and categories. Public API: {@link ProductCatalog}.
 */
@ApplicationModule(allowedDependencies = {"shared :: domain", "shared :: exceptions"})
package com.brotherselectronics.orderregistration.catalog;

import org.springframework.modulith.ApplicationModule;
