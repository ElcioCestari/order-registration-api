package com.brotherselectronics.orderregistration.catalog.mappers;

import com.brotherselectronics.orderregistration.catalog.dtos.ProductRequestDTO;
import com.brotherselectronics.orderregistration.catalog.dtos.ProductResponseDTO;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.domains.mappers.BaseMapper;
import org.mapstruct.*;

import static org.mapstruct.NullValueCheckStrategy.*;
import static org.mapstruct.NullValuePropertyMappingStrategy.*;

@Mapper(componentModel = "spring")
public interface ProductMapper extends BaseMapper<Product, ProductRequestDTO, ProductResponseDTO> {

    @BeanMapping(nullValuePropertyMappingStrategy = IGNORE, nullValueCheckStrategy = ALWAYS)
    void merge(ProductRequestDTO source, @MappingTarget Product target);
}