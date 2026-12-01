package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductCatalogServiceTest {

    @Mock
    private ProductRepository repository;

    @InjectMocks
    private ProductCatalogService service;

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
