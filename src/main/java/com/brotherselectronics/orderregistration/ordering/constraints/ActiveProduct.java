package com.brotherselectronics.orderregistration.ordering.constraints;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;

/**
 * The annotated id must belong to a product that is for sale (ACTIVE): an order cannot take an unknown or an
 * inactive product. A null id is valid: leave it to @NotNull.
 */
@Target({FIELD, PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Constraint(validatedBy = ActiveProductValidator.class)
public @interface ActiveProduct {

    String message() default "Invalid id: product not found or inactive";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
