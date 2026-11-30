package com.brotherselectronics.orderregistration.identity.mappers;

import com.brotherselectronics.orderregistration.identity.dtos.SystemUserUpdateRequestDTO;
import com.brotherselectronics.orderregistration.identity.mappers.SystemUserMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static com.brotherselectronics.orderregistration.testsutils.GenericFactory.buildObjectOfAnyType;
import static org.junit.jupiter.api.Assertions.fail;

class SystemUserMapperTest {

    private final SystemUserMapper mapper = Mappers.getMapper(SystemUserMapper.class);

    @Test
    void toEntity_givenUserToBeUpdated_thenDontThrowException() {
        try {
            mapper.toEntity(buildObjectOfAnyType(SystemUserUpdateRequestDTO.class));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }
}