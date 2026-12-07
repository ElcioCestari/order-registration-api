package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.ProductSnapshot;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus.ACTIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductCatalogServiceTest {

    @Mock
    private ProductRepository repository;

    @InjectMocks
    private ProductCatalogService service;

    @Test
    void exists_whenTheRepositoryHasTheIdThenReturnTrue() {
        when(repository.existsById("some-id")).thenReturn(true);
        assertThat(service.exists("some-id")).isTrue();
    }

    @Test
    void exists_whenTheRepositoryDoesNotHaveTheIdThenReturnFalse() {
        when(repository.existsById("some-id")).thenReturn(false);
        assertThat(service.exists("some-id")).isFalse();
    }

    @Test
    void findActive_copiesIdNameAndSalePrice() {
        Product product = new ProductFaker().getEntity();
        product.setId("p1");
        when(repository.findAllByIdInAndStatus(List.of("p1"), ACTIVE)).thenReturn(List.of(product));

        assertThat(service.findActive(List.of("p1")))
                .containsExactly(new ProductSnapshot("p1", product.getName(), product.getUnitPurchaseSale()));
    }

    @Test
    void isActive_whenTheProductIsActiveThenReturnTrue() {
        when(repository.existsByIdAndStatus("some-id", ACTIVE)).thenReturn(true);
        assertThat(service.isActive("some-id")).isTrue();
    }

    /** Unknown and inactive ids look the same to the repository query: no ACTIVE product with that id. */
    @Test
    void isActive_whenTheProductIsUnknownOrInactiveThenReturnFalse() {
        when(repository.existsByIdAndStatus("some-id", ACTIVE)).thenReturn(false);
        assertThat(service.isActive("some-id")).isFalse();
    }
}
