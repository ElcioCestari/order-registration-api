package com.brotherselectronics.orderregistration.ordering.constraints;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Not a @Component: Hibernate Validator creates it through Spring, which injects the constructor.
 */
public class ExistingProductValidator implements ConstraintValidator<ExistingProduct, String> {

    private final ProductCatalog productCatalog;

    public ExistingProductValidator(ProductCatalog productCatalog) {
        this.productCatalog = productCatalog;
    }

    @Override
    public boolean isValid(String productId, ConstraintValidatorContext context) {
        return productId == null || productCatalog.exists(productId);
    }
}
