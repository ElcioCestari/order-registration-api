package com.brotherselectronics.orderregistration.ordering.constraints;

import com.brotherselectronics.orderregistration.identity.UserDirectory;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Not a @Component: Hibernate Validator creates it through Spring, which injects the constructor.
 */
public class ExistingUserValidator implements ConstraintValidator<ExistingUser, String> {

    private final UserDirectory userDirectory;

    public ExistingUserValidator(UserDirectory userDirectory) {
        this.userDirectory = userDirectory;
    }

    @Override
    public boolean isValid(String userId, ConstraintValidatorContext context) {
        return userId == null || userDirectory.exists(userId);
    }
}
