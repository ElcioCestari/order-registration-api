package com.brotherselectronics.orderregistration.catalog.mappers;

import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;


class ProductMapperTest {

    private final ProductMapper mapper = Mappers.getMapper(ProductMapper.class);

    @Test
    void testWasDefined() {
        assertNotNull(mapper);
    }

    @Test
    void merge_givenSourceWithNull_assertThatTargetWillPreserveOldValue() {
        var source = ProductRequestDTO.builder()
                .name("new name")
                .build();

        Product target = Product.builder()
                .unitPurchaseSale(BigDecimal.ONE)
                .unitPurchasePrice(BigDecimal.TEN)
                .haveInStock(true)
                .description("anything")
                .name("any name")
                .build();
        mapper.merge(source, target);
        assertThat(target.getDescription()).isNotNull();
        assertThat(target.getName()).isEqualTo("new name");
    }

    @Test
    void toCatalogResponse_keepsTheSalePriceAndDropsTheCost() {
        Product entity = Product.builder()
                .name("phone")
                .unitPurchaseSale(new BigDecimal("1100.00"))
                .unitPurchasePrice(new BigDecimal("1000.00"))
                .build();
        entity.setId("p1");

        var dto = mapper.toCatalogResponse(entity);

        assertThat(dto.getId()).isEqualTo("p1");
        assertThat(dto.getName()).isEqualTo("phone");
        assertThat(dto.getUnitPurchaseSale()).isEqualTo("1100.00");
        assertThat(dto).hasNoNullFieldsOrPropertiesExcept("description", "category", "stock");
    }
}
