package com.brotherselectronics.orderregistration.identity.repositories;

import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.shared.repositories.BaseRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends BaseRepository<SystemUser, String> {
    @Override
    default Class<SystemUser> getEntityClass() {
        return SystemUser.class;
    }

    Optional<SystemUser> findByUsername(String login);
}