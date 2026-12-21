package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus;
import com.brotherselectronics.orderregistration.catalog.dtos.CatalogProductResponseDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductResponseDTO;
import com.brotherselectronics.orderregistration.catalog.mappers.ProductMapper;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus.ACTIVE;
import static com.brotherselectronics.orderregistration.catalog.services.ProductSort.ADMIN_FIELDS;
import static com.brotherselectronics.orderregistration.catalog.services.ProductSort.CATALOG_FIELDS;

/**
 * Products for both audiences: the ADMIN management view ({@link ProductResponseDTO}, with the cost price)
 * and the catalog every profile reads ({@link CatalogProductResponseDTO}, without it). Each view has its own
 * caches, so a cached admin response is never served by the catalog; every write evicts both.
 * The catalog only shows ACTIVE products; the admin view shows every product, optionally filtered by status.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    /** The most products one page may hold; a bigger size is a 4xx, not a heavy query. */
    public static final int MAX_PAGE_SIZE = 100;
    static final String ADMIN_BY_ID = "products";
    static final String ADMIN_LISTS = "productFindAll";
    static final String CATALOG_BY_ID = "catalogProducts";
    static final String CATALOG_LISTS = "catalogProductFindAll";

    private final ProductMapper mapper;
    private final ProductRepository productRepository;

    // Catalog (every profile): ACTIVE products only

    @Cacheable(CATALOG_LISTS)
    public Page<CatalogProductResponseDTO> findCatalog(final Integer page, final Integer size, final String... sort) {
        Pageable pageable = PageRequest.of(page, size, ProductSort.parse(CATALOG_FIELDS, sort));
        Page<Product> productPage = productRepository.findPage(ACTIVE, pageable);
        return new PageImpl<>(mapper.toCatalogResponseList(productPage.toList()), pageable,
                productPage.getTotalElements());
    }

    @Cacheable(CATALOG_LISTS)
    public List<CatalogProductResponseDTO> findCatalog() {
        return mapper.toCatalogResponseList(productRepository.findAllByStatus(ACTIVE));
    }

    @Cacheable(cacheNames = CATALOG_BY_ID, key = "#id")
    public CatalogProductResponseDTO findCatalogById(String id) {
        // an inactive product is not for sale, so for the catalog it does not exist
        return productRepository.findByIdAndStatus(id, ACTIVE)
                .map(mapper::toCatalogResponse)
                .orElseThrow(() -> new NotFoundException("Product not found with id: " + id));
    }

    // Management (ADMIN): every product; a null status means no filter

    @Cacheable(ADMIN_LISTS)
    public Page<ProductResponseDTO> findAll(final Integer page, final Integer size, final ProductStatus status,
                                            final String... sort) {
        Pageable pageable = PageRequest.of(page, size, ProductSort.parse(ADMIN_FIELDS, sort));
        Page<Product> productPage = productRepository.findPage(status, pageable);
        return new PageImpl<>(mapper.toDtoResponseList(productPage.toList()), pageable,
                productPage.getTotalElements());
    }

    @Cacheable(ADMIN_LISTS)
    public List<ProductResponseDTO> findAll(final ProductStatus status) {
        return mapper.toDtoResponseList(status == null
                ? productRepository.findAll()
                : productRepository.findAllByStatus(status));
    }

    @Cacheable(cacheNames = ADMIN_BY_ID, key = "#id")
    public ProductResponseDTO findById(String id) {
        return mapper.toDtoResponse(getProductFromRepositoryOrThrowNotFoundException(id));
    }

    @CacheEvict(allEntries = true, cacheNames = {ADMIN_LISTS, CATALOG_LISTS})
    public ProductResponseDTO save(ProductRequestDTO dto) {
        Product product = mapper.toEntity(dto);
        productRepository.save(product);
        return mapper.toDtoResponse(product);
    }

    @Caching(put = @CachePut(cacheNames = ADMIN_BY_ID, key = "#id"), evict = {
        @CacheEvict(allEntries = true, cacheNames = {ADMIN_LISTS, CATALOG_LISTS}),
        @CacheEvict(cacheNames = CATALOG_BY_ID, key = "#id")
    })
    public ProductResponseDTO update(ProductRequestDTO dto, String id) {
        Product productSaved = this.getProductFromRepositoryOrThrowNotFoundException(id);
        Product productToMerge = mapper.toEntity(dto);
        // a PUT replaces the product's data, not its lifecycle: the status only changes through activate/deactivate
        BeanUtils.copyProperties(productToMerge, productSaved, "id", "status");
        productRepository.save(productSaved);
        return mapper.toDtoResponse(productSaved);
    }

    @Caching(put = @CachePut(cacheNames = ADMIN_BY_ID, key = "#id"), evict = {
        @CacheEvict(allEntries = true, cacheNames = {ADMIN_LISTS, CATALOG_LISTS}),
        @CacheEvict(cacheNames = CATALOG_BY_ID, key = "#id")
    })
    public ProductResponseDTO patch(ProductRequestDTO dto, String id) {
        Product product = getProductFromRepositoryOrThrowNotFoundException(id);
        mapper.merge(dto, product);
        productRepository.save(product);
        return mapper.toDtoResponse(product);
    }

    /** Takes the product off sale. Idempotent: deactivating an INACTIVE product changes nothing. */
    @Caching(put = @CachePut(cacheNames = ADMIN_BY_ID, key = "#id"), evict = {
        @CacheEvict(allEntries = true, cacheNames = {ADMIN_LISTS, CATALOG_LISTS}),
        @CacheEvict(cacheNames = CATALOG_BY_ID, key = "#id")
    })
    public ProductResponseDTO deactivate(String id) {
        Product product = getProductFromRepositoryOrThrowNotFoundException(id);
        product.deactivate();
        productRepository.save(product);
        return mapper.toDtoResponse(product);
    }

    /** Puts the product back on sale. Idempotent: activating an ACTIVE product changes nothing. */
    @Caching(put = @CachePut(cacheNames = ADMIN_BY_ID, key = "#id"), evict = {
        @CacheEvict(allEntries = true, cacheNames = {ADMIN_LISTS, CATALOG_LISTS}),
        @CacheEvict(cacheNames = CATALOG_BY_ID, key = "#id")
    })
    public ProductResponseDTO activate(String id) {
        Product product = getProductFromRepositoryOrThrowNotFoundException(id);
        product.activate();
        productRepository.save(product);
        return mapper.toDtoResponse(product);
    }

    private Product getProductFromRepositoryOrThrowNotFoundException(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product not found with id: " + id));
    }
}
