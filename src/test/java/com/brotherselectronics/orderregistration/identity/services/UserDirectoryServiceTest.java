package com.brotherselectronics.orderregistration.identity.services;

import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDirectoryServiceTest {

    @Mock
    private UserRepository repository;

    @InjectMocks
    private UserDirectoryService service;

    @Test
    void exists_whenRepositoryHasTheIdThenReturnTrue() {
        when(repository.existsById("some-id")).thenReturn(true);
        assertThat(service.exists("some-id")).isTrue();
    }

    @Test
    void exists_whenRepositoryDoesNotHaveTheIdThenReturnFalse() {
        when(repository.existsById("some-id")).thenReturn(false);
        assertThat(service.exists("some-id")).isFalse();
    }
}
