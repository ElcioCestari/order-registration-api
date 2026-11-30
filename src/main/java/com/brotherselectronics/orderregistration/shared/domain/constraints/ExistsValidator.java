package com.brotherselectronics.orderregistration.shared.domain.constraints;

import com.brotherselectronics.orderregistration.shared.repositories.BaseRepository;
import com.brotherselectronics.orderregistration.shared.utils.RepositoryFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

@Component
public class ExistsValidator implements ConstraintValidator<ConstraintExists, String> {

    /**
     * TODO existe uma falha nos testes, principalmente nos de controllers pois não esta sendo possível mockar
     * o comportamento do ExistsValidator, mesmo utilizando o mockito when(), ele esta chamando o metodo real
     * e lançando exceção. Portanto deve ser verificado ou uma melhoria no projeto
     * ou remover a funcionalidade do ExistsValidator
     */
    private BaseRepository repository;
    @Autowired
    private RepositoryFactory repositoryFactory;

    @Override
    public void initialize(ConstraintExists constraintAnnotation) {
        ConstraintValidator.super.initialize(constraintAnnotation);
        repository = repositoryFactory.getRepository(constraintAnnotation.entityRepository());
    }

    @Override
    public boolean isValid(String id, ConstraintValidatorContext context) {
        // null is left to @NotNull/@NotEmpty, as Bean Validation recommends
        return id == null || repository.findById(id).isPresent();
    }
}
