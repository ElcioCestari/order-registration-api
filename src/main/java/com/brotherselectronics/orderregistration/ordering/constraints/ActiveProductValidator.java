package com.brotherselectronics.orderregistration.ordering.constraints;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Not a @Component: Hibernate Validator creates it through Spring, which injects the constructor.
 */
public class ActiveProductValidator implements ConstraintValidator<ActiveProduct, String> {

    private final ProductCatalog productCatalog;

    public ActiveProductValidator(ProductCatalog productCatalog) {
        this.productCatalog = productCatalog;
    }

    @Override
    public boolean isValid(String productId, ConstraintValidatorContext context) {
        return productId == null || productCatalog.isActive(productId);
    }
}
