package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.orderregistration.shared.exceptions.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Sort;

import static com.brotherselectronics.orderregistration.catalog.services.ProductSort.ADMIN_FIELDS;
import static com.brotherselectronics.orderregistration.catalog.services.ProductSort.CATALOG_FIELDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.data.domain.Sort.Order.asc;
import static org.springframework.data.domain.Sort.Order.desc;

class ProductSortUnitTest {

    @Test
    void aFieldAloneIsAscending() {
        assertThat(ProductSort.parse(CATALOG_FIELDS, "name")).isEqualTo(Sort.by(asc("name")));
    }

    @Test
    void theDirectionFollowsItsField() {
        assertThat(ProductSort.parse(CATALOG_FIELDS, "unitPurchaseSale", "desc", "name"))
                .isEqualTo(Sort.by(desc("unitPurchaseSale"), asc("name")));
    }

    @Test
    void aRepeatedParameterReadsTheSame() {
        assertThat(ProductSort.parse(CATALOG_FIELDS, "unitPurchaseSale,DESC", "name"))
                .isEqualTo(Sort.by(desc("unitPurchaseSale"), asc("name")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"unitPurchasePrice", "status", "banana", "desc", ""})
    void theCatalogRefusesWhatItDoesNotShow(String field) {
        assertThatThrownBy(() -> ProductSort.parse(CATALOG_FIELDS, field)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void theAdminMaySortByCost() {
        assertThat(ProductSort.parse(ADMIN_FIELDS, "unitPurchasePrice")).isEqualTo(Sort.by(asc("unitPurchasePrice")));
    }
}
