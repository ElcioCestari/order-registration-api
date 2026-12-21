package com.brotherselectronics.orderregistration.identity.repositories;

import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends MongoRepository<SystemUser, String> {

    Optional<SystemUser> findByUsername(String login);

    /** How many users hold the ADMIN role: the last one cannot be deleted. */
    @Query(value = "{ 'authorities.role': 'ADMIN' }", count = true)
    long countAdmins();
}