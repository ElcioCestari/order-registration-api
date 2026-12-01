package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductMapper mapper;
    private final ProductRepository productRepository;

    @Cacheable("productFindAll")
    public Page<ProductResponseDTO> findAll(final Integer page, final Integer size, final String... sort) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(sort));
        Page<Product> productPage = productRepository.findAll(pageable);
        return new PageImpl<>(mapper.toDtoResponseList(
                productPage.toList()),
                pageable,
                productPage.getTotalElements()
        );
    }

    @Cacheable("productFindAll")
    public List<ProductResponseDTO> findAll() {
        List<Product> productList = productRepository.findAll();
        return mapper.toDtoResponseList(productList);
    }

    @Cacheable(cacheNames = "products", key = "#id")
    public ProductResponseDTO findById(String id) {
        Product product = getProductFromRepositoryOrThrowNotFoundException(id);
        return mapper.toDtoResponse(product);
    }

    @CacheEvict(allEntries = true, cacheNames = "productFindAll")
    public ProductResponseDTO save(ProductRequestDTO dto) {
        Product product = mapperToProduct(dto);
        productRepository.save(product);
        return mapper.toDtoResponse(product);
    }

    @CachePut(cacheNames = "products", key = "#id")
    @CacheEvict(allEntries = true, cacheNames = "productFindAll")
    public ProductResponseDTO update(ProductRequestDTO dto, String id) {
        Product productSaved = this.getProductFromRepositoryOrThrowNotFoundException(id);
        Product productToMerge = mapperToProduct(dto);
        BeanUtils.copyProperties(productToMerge, productSaved, "id");
        productRepository.save(productSaved);
        return mapper.toDtoResponse(productSaved);
    }

    @Caching(evict = {
        @CacheEvict(allEntries = true, cacheNames = "productFindAll"),
        @CacheEvict(cacheNames = "products", key = "#id")
    })
    public void delete(String id) {
        this.getProductFromRepositoryOrThrowNotFoundException(id);
        productRepository.deleteById(id);
    }

    private Product mapperToProduct(ProductRequestDTO dto) {
        return mapper.toEntity(dto);
    }

    private Product getProductFromRepositoryOrThrowNotFoundException(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product not found with id: " + id));
    }

    @CachePut(cacheNames = "products", key = "#id")
    @CacheEvict(allEntries = true, cacheNames = "productFindAll")
    public ProductResponseDTO patch(ProductRequestDTO dto, String id) {
        Product product = getProductFromRepositoryOrThrowNotFoundException(id);
        mapper.merge(dto, product);
        productRepository.save(product);
        return mapper.toDtoResponse(product);
    }
}