package com.brotherselectronics.orderregistration.catalog.repositories;

import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.configs.MongoConfig;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import jakarta.validation.ConstraintViolationException;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;

import static com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus.ACTIVE;
import static com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus.INACTIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.data.domain.Sort.Direction.DESC;
import static org.springframework.data.domain.Sort.by;

@DataMongoTest
@ExtendWith(SpringExtension.class)
@Import(MongoConfig.class)
class ProductRepositoryTest {

    @Autowired
    private ProductRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        repository.saveAll(List.of(
                new ProductFaker().getEntity(),
                new ProductFaker().getEntity(),
                new ProductFaker().getEntity()));
    }

    @Test
    void save() {
        Product entity = new ProductFaker().getEntity();
        Product save = this.repository.save(entity);
        assertThat(save).isNotNull();
    }

    @Test
    void save_whenUserPasswordEmptyThenShouldNotBeSaved() {
        var entity = Product.builder().build();
        entity.setName("");
        assertThatThrownBy(() -> repository.save(entity)).isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void save_whenCostAndDescriptionAreMissing_thenSaves() {
        var entity = new ProductFaker().getEntity();
        entity.setUnitPurchasePrice(null);
        entity.setDescription(null);
        assertThat(repository.save(entity).getId()).isNotNull();
    }

    @Test
    void save_whenSalePriceIsMissing_thenShouldNotBeSaved() {
        var entity = new ProductFaker().getEntity();
        entity.setUnitPurchaseSale(null);
        assertThatThrownBy(() -> repository.save(entity)).isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void save_whenSalePriceIsZero_thenShouldNotBeSaved() {
        var entity = new ProductFaker().getEntity();
        entity.setUnitPurchaseSale(BigDecimal.ZERO);
        assertThatThrownBy(() -> repository.save(entity)).isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void findAll_whenSuccessful_thenReturnList() {
        assertThat(repository.findAll()).isNotEmpty();
    }

    @Test
    void findAllPageable_whenSuccessful_thenReturnList() {
        var pageable = PageRequest.of(1, 2, by("name"));
        Page<Product> all = repository.findAll(pageable);
        assertThat(all.getContent()).hasSize(1);
        assertThat(all.getTotalElements()).isEqualTo(3);
    }

    @Test
    void findByStatus_whenOneProductIsInactive_thenOnlyItsStatusFindsIt() {
        var inactive = new ProductFaker().getEntity();
        inactive.deactivate();
        String id = repository.save(inactive).getId();

        assertThat(repository.findAllByStatus(ACTIVE)).hasSize(3);
        assertThat(repository.findAllByStatus(INACTIVE)).extracting(Product::getId).containsExactly(id);
        assertThat(repository.findPage(ACTIVE, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(3);
        assertThat(repository.findByIdAndStatus(id, ACTIVE)).isEmpty();
        assertThat(repository.findByIdAndStatus(id, INACTIVE)).isPresent();
    }

    /** Prices are stored as strings: as strings, 100 would come before 20 and 5.5 after both. */
    @Test
    void findPage_ordersPricesByValue() {
        repository.deleteAll();
        saveWith("A", "100.00");
        saveWith("B", "5.5");
        saveWith("C", "20");

        assertThat(repository.findPage(null, PageRequest.of(0, 10, by("unitPurchaseSale"))))
                .extracting(Product::getName).containsExactly("B", "C", "A");
        assertThat(repository.findPage(ACTIVE, PageRequest.of(0, 10, by(DESC, "unitPurchaseSale"))))
                .extracting(Product::getName).containsExactly("A", "C", "B");
        assertThat(repository.findAll()).extracting(Product::getUnitPurchaseSale)
                .contains(new BigDecimal("100.00"), new BigDecimal("5.5"));
    }

    @Test
    void findPage_ordersNamesAsTheAlphabetDoes() {
        repository.deleteAll();
        saveWith("Zebra", "1");
        saveWith("cabo", "1");
        saveWith("Água", "1");
        saveWith("Banco", "1");

        assertThat(repository.findPage(null, PageRequest.of(0, 10, by("name"))))
                .extracting(Product::getName).containsExactly("Água", "Banco", "cabo", "Zebra");
    }

    @Test
    void findPage_whenProductsTie_thenEachOneIsOnExactlyOnePage() {
        repository.deleteAll();
        for (int i = 0; i < 25; i++) {
            saveWith("Product " + i, "10");
        }

        var ids = new HashSet<String>();
        for (int page = 0; page < 5; page++) {
            repository.findPage(ACTIVE, PageRequest.of(page, 5, by("unitPurchaseSale")))
                    .forEach(product -> ids.add(product.getId()));
        }

        assertThat(ids).hasSize(25);
    }

    @Test
    void findPage_whenAProductHasNoCost_thenStillListsIt() {
        var withoutCost = new ProductFaker().getEntity();
        withoutCost.setUnitPurchasePrice(null);
        repository.save(withoutCost);

        assertThat(repository.findPage(null, PageRequest.of(0, 10, by("unitPurchasePrice"))).getContent()).hasSize(4);
    }

    private void saveWith(String name, String price) {
        var product = new ProductFaker().getEntity();
        product.setName(name);
        product.setUnitPurchaseSale(new BigDecimal(price));
        repository.save(product);
    }

    @Test
    void findAllByIdInAndStatus_returnsOnlyTheRequestedActiveProducts() {
        var active = repository.save(new ProductFaker().getEntity());
        var inactive = new ProductFaker().getEntity();
        inactive.deactivate();
        inactive = repository.save(inactive);

        var found = repository.findAllByIdInAndStatus(List.of(active.getId(), inactive.getId(), "unknown"), ACTIVE);

        assertThat(found).extracting(Product::getId).containsExactly(active.getId());
    }

    @Test
    void findAllCustom_whenSuccessful_thenReturnList() {
        var allPriceProduct = repository.findPriceProduct();
        assertThat(allPriceProduct.get(0).getCategoryName()).isNotNull();
    }
}