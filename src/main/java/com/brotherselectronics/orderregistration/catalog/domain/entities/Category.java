package com.brotherselectronics.orderregistration.catalog.domain.entities;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum Category {
    ELETRONIC("Eletrônicos"),
    NOT_DEFINED("Sem categoria");

    private final String value;
}
