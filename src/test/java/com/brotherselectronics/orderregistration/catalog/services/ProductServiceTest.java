package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.fakers.EntityFake;
import com.brotherselectronics.fakers.ProductFaker;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductResponseDTO;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.mappers.ProductMapper;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static java.lang.String.valueOf;
import static java.util.Optional.ofNullable;
import static com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus.ACTIVE;
import static com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus.INACTIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
// Boot 4 no longer initializes @Mock/@InjectMocks in Spring tests; MockitoExtension does.
// LENIENT keeps the previous behavior, where unused stubs did not fail the test.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductServiceTest {
    private static final String FAIL_MSG = "Must to be throw an exception and don't was threw.";
    private static final EntityFake<Product, ProductRequestDTO, ProductResponseDTO> fake = new ProductFaker();

    private ProductService service;
    @Autowired
    private ProductMapper mapper;
    @Mock
    private ProductRepository repository;

    @BeforeEach
    void setUp() {
        service = new ProductService(mapper, repository);
    }

    @Test
    void findAll_whenHasDataThenReturnNotEmptyList() {
        when(repository.findAll()).thenReturn((List<Product>) fake.getEntityCollection());
        assertThat(service.findAll(null)).isNotEmpty();
    }

    @Test
    void findAll_whenHasNotDataThenReturnEmptyList() {
        when(repository.findAll()).thenReturn((List<Product>) fake.getEmptyEntityCollection());
        assertThat(service.findAll(null)).isEmpty();
    }

    @Test
    void findAllPageable_whenHasNotDataThenReturnEmptyList() {
        var pageable = PageRequest.of(1, 2, Sort.by("name"));

        when(repository.findAll(pageable))
                .thenReturn(new PageImpl<>((List<Product>) fake.getEmptyEntityCollection()));

        assertThat(service.findAll(1, 2, null, "name")).isEmpty();
    }

    @Test
    void findAllPageable_whenHasDataThenReturnNotEmptyList() {
        var pageable = PageRequest.of(1, 2, Sort.by("name"));
        when(repository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>((List<Product>) fake.getEntityCollection(20)));
        Page<ProductResponseDTO> all = service.findAll(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                null,
                valueOf(pageable.getSort()));

        assertThat(all).isNotEmpty();
    }

    @Test
    void findAll_whenStatusIsGivenThenFiltersByIt() {
        when(repository.findAllByStatus(INACTIVE)).thenReturn(List.of(fake.getEntity()));

        assertThat(service.findAll(INACTIVE)).hasSize(1);
        verify(repository).findAllByStatus(INACTIVE);
    }

    @Test
    void findCatalog_readsOnlyActiveProducts() {
        when(repository.findAllByStatus(ACTIVE)).thenReturn(List.of(fake.getEntity()));

        assertThat(service.findCatalog()).hasSize(1);
        verify(repository).findAllByStatus(ACTIVE);
    }

    @Test
    void findCatalogById_whenProductIsNotActiveThenThrowNotFound() {
        when(repository.findByIdAndStatus("fakeId", ACTIVE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findCatalogById("fakeId"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Product not found with id: fakeId");
    }

    @Test
    void findById_whenFoundThenReturnResponseDTO() {
        when(repository.findById(anyString())).thenReturn(ofNullable(fake.getEntity()));

        assertEquals(fake.getResponseDTO().getName(), service.findById("any id").getName());
    }

    @Test
    void findById_whenNotFound_thenThrowAnException() {
        when(repository.findById(anyString())).thenReturn(Optional.empty());

        ProductResponseDTO dto = null;
        String anyId = "any id";
        try {
            dto = service.findById(anyId);
            fail(FAIL_MSG);
        } catch (NotFoundException e) {
            assertEquals(e.getMessage(), "Product not found with id: " + anyId);
        }
        assertNull(dto);
    }

    @Test
    void save_whenSuccessful() {
        var fakeRequestDTO = fake.getRequestDTO();
        var fakeEntity = fake.getEntity();

        when(repository.save(any(Product.class))).thenReturn(fakeEntity);

        var productResponseDTO = service.save(fakeRequestDTO);

        assertThat(productResponseDTO).isNotNull();
        assertEquals(productResponseDTO.getName(), fakeRequestDTO.getName());
    }

    @Test
    void update_whenSuccessful() {
        var fakeNewProduct = fake.getRequestDTO();
        var fakeEntity = fake.getEntity();

        when(repository.save(any(Product.class))).thenReturn(fakeEntity);

        var fakeId = "fakeId";
        when(repository.findById(fakeId)).thenReturn(ofNullable(fakeEntity));

        var productResponseDTO = service.update(fakeNewProduct, fakeId);

        assertThat(productResponseDTO).isNotNull();
        assertEquals(productResponseDTO.getName(), fakeNewProduct.getName());
    }

    @Test
    void update_whenSuccessfulThenSavesTheExistingProductKeepingItsIdAndRequestValues() {
        var existing = fake.getEntity();
        existing.setId("fakeId");
        var request = fake.getRequestDTO();
        request.setDescription(null);
        request.setHaveInStock(!existing.isHaveInStock());
        when(repository.findById("fakeId")).thenReturn(ofNullable(existing));

        service.update(request, "fakeId");

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo("fakeId");
        assertThat(saved.getValue().isHaveInStock()).isEqualTo(request.isHaveInStock());
        // PUT replaces the product: a field missing from the request is cleared, not kept
        assertThat(saved.getValue().getDescription()).isNull();
    }

    @Test
    void update_whenFail() {
        ProductRequestDTO fakeNewProduct = fake.getRequestDTO();

        String fakeId = "fakeId";
        when(repository.findById(fakeId)).thenReturn(Optional.empty());
        ProductResponseDTO productResponseDTO = null;
        try {
            productResponseDTO = service.update(fakeNewProduct, fakeId);
            fail(FAIL_MSG);
        } catch (NotFoundException e) {
            assertEquals(e.getMessage(), "Product not found with id: " + fakeId);
        }
        assertThat(productResponseDTO).isNull();
    }

    @Test
    void save_whenSuccessfulThenTheNewProductIsActive() {
        var response = service.save(fake.getRequestDTO());

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ACTIVE);
        assertThat(response.getStatus()).isEqualTo(ACTIVE);
    }

    @Test
    void update_whenProductIsInactiveThenKeepsItInactive() {
        var existing = fake.getEntity();
        existing.deactivate();
        when(repository.findById("fakeId")).thenReturn(ofNullable(existing));

        service.update(fake.getRequestDTO(), "fakeId");

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(INACTIVE);
    }

    @Test
    void deactivate_whenActiveThenSavesItInactive() {
        when(repository.findById("fakeId")).thenReturn(ofNullable(fake.getEntity()));

        var response = service.deactivate("fakeId");

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(INACTIVE);
        assertThat(response.getStatus()).isEqualTo(INACTIVE);
    }

    @Test
    void deactivate_whenAlreadyInactiveThenStaysInactive() {
        var existing = fake.getEntity();
        existing.deactivate();
        when(repository.findById("fakeId")).thenReturn(ofNullable(existing));

        assertThat(service.deactivate("fakeId").getStatus()).isEqualTo(INACTIVE);
    }

    @Test
    void activate_whenInactiveThenSavesItActive() {
        var existing = fake.getEntity();
        existing.deactivate();
        when(repository.findById("fakeId")).thenReturn(ofNullable(existing));

        var response = service.activate("fakeId");

        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ACTIVE);
        assertThat(response.getStatus()).isEqualTo(ACTIVE);
    }

    @Test
    void activate_whenAlreadyActiveThenStaysActive() {
        when(repository.findById("fakeId")).thenReturn(ofNullable(fake.getEntity()));

        assertThat(service.activate("fakeId").getStatus()).isEqualTo(ACTIVE);
    }

    @Test
    void deactivate_whenNotFoundThenThrowNotFound() {
        when(repository.findById("fakeId")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deactivate("fakeId"))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Product not found with id: fakeId");
    }
}