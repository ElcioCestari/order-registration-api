package com.brotherselectronics.orderregistration.catalog.mappers;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.dtos.CatalogProductResponseDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductResponseDTO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

import static org.mapstruct.NullValueCheckStrategy.ALWAYS;
import static org.mapstruct.NullValuePropertyMappingStrategy.IGNORE;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    ProductResponseDTO toDtoResponse(Product entity);

    List<ProductResponseDTO> toDtoResponseList(List<Product> entityList);

    CatalogProductResponseDTO toCatalogResponse(Product entity);

    List<CatalogProductResponseDTO> toCatalogResponseList(List<Product> entityList);

    /** The status is not part of the request: a new product starts ACTIVE (see {@link Product}). */
    @Mapping(target = "status", ignore = true)
    Product toEntity(ProductRequestDTO dtoRequest);

    @BeanMapping(nullValuePropertyMappingStrategy = IGNORE, nullValueCheckStrategy = ALWAYS)
    @Mapping(target = "status", ignore = true)
    void merge(ProductRequestDTO source, @MappingTarget Product target);
}