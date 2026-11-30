package com.brotherselectronics.orderregistration.ordering.domain.entities;

import com.brotherselectronics.orderregistration.domains.entities.BaseEntityImp;
import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@EqualsAndHashCode(callSuper = true)
public class OrderItem extends BaseEntityImp {

    private String productId;
    private int quantity;

}
