package com.brotherselectronics.orderregistration.shared.domain.entities;

import lombok.Data;
import lombok.experimental.FieldNameConstants;
import jakarta.validation.constraints.NotBlank;

import static java.util.Objects.isNull;
import static java.util.UUID.randomUUID;

@Data
@FieldNameConstants
public abstract class BaseEntityImp {
    @NotBlank
    protected String id;

    protected BaseEntityImp(String id) {
        if (isNull(id)) {
            this.id = randomUUID().toString();
        } else {
            this.id = id;
        }
    }

    protected BaseEntityImp() {
        this(randomUUID().toString());
    }

}
