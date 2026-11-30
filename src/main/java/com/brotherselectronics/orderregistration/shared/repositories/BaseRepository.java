package com.brotherselectronics.orderregistration.shared.repositories;

import com.brotherselectronics.orderregistration.shared.domain.entities.BaseEntity;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface BaseRepository<T extends BaseEntity, U> extends MongoRepository<T, U> {

    default boolean supports(Class<?> clazz) {
        return getEntityClass().equals(clazz);
    }

    Class<T> getEntityClass();
}