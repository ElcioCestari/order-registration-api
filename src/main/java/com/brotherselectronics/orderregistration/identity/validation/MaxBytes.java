package com.brotherselectronics.orderregistration.identity.validation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.RetentionPolicy.RUNTIME;
import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * At most {@code value} bytes in UTF-8. {@code @Size} counts characters, which is not the same: "ç" takes two
 * bytes and an emoji four, so a 40-character password may go over the 72 bytes that BCrypt accepts.
 * {@code null} is valid, as in every other constraint.
 */
@Documented
@Target(FIELD)
@Retention(RUNTIME)
@Constraint(validatedBy = MaxBytes.Validator.class)
public @interface MaxBytes {

    int value();

    String message() default "{com.brotherselectronics.orderregistration.identity.validation.MaxBytes.message}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<MaxBytes, String> {
        private int max;

        @Override
        public void initialize(MaxBytes constraint) {
            this.max = constraint.value();
        }

        @Override
        public boolean isValid(String text, ConstraintValidatorContext context) {
            return text == null || text.getBytes(UTF_8).length <= max;
        }
    }
}
