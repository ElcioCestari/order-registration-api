package com.brotherselectronics.orderregistration.identity.repositories;

import com.brotherselectronics.fakers.UserFaker;
import com.brotherselectronics.orderregistration.configs.MongoConfig;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import jakarta.validation.ConstraintViolationException;

import java.util.Optional;

import static com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser.Factory.customer;
import static java.util.UUID.randomUUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

@DataMongoTest
@ExtendWith(SpringExtension.class)
@Import(MongoConfig.class)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;
    private SystemUser fakeUser;

    @BeforeEach
    void setUp() {
        fakeUser = new UserFaker().getEntity();
    }

    @AfterEach
    void tearDown() {
        userRepository.delete(fakeUser);
    }

    @Test
    void countAdmins_countsOnlyUsersWithTheAdminRole() {
        long before = userRepository.countAdmins();
        userRepository.save(customer("customer-" + randomUUID(), "password-123"));
        assertThat(userRepository.countAdmins()).isEqualTo(before);
        userRepository.save(SystemUser.Factory.buildAdmin("admin-" + randomUUID(), "password-123"));
        assertThat(userRepository.countAdmins()).isEqualTo(before + 1);
    }

    @Test
    void findByLogin() {
        Optional<SystemUser> user = userRepository.findByUsername(fakeUser.getUsername());
        assertThat(user).isNotNull();
    }

    @Test
    void deleteByLogin() {
        try {
            userRepository.findById(fakeUser.getId())
                    .ifPresentOrElse(systemUser -> userRepository.delete(systemUser), RuntimeException::new);
        } catch (Exception e) {
            fail("should not be throw exception");
        }

    }

    @Test
    void save() {
        var user = customer(randomUUID().toString(), randomUUID().toString());
        assertThat(userRepository.save(user)).isNotNull();
    }

    @Test
    void save_whenUserPasswordEmptyThenShouldNotBeSaved() {
        var user = customer(randomUUID().toString(), randomUUID().toString());
        user.setPassword("");
        assertThatThrownBy(() -> userRepository.save(user)).isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void save_whenAlreadyExistsAnUserWithTheSameUserName() {
        userRepository.insert(fakeUser);
        var invalidUser = customer(fakeUser.getUsername(), randomUUID().toString());
        assertThrows(DuplicateKeyException.class, () -> userRepository.insert(invalidUser));

    }
}