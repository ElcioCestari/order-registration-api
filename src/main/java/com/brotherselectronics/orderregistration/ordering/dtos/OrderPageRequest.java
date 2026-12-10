package com.brotherselectronics.orderregistration.ordering.dtos;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.Order.Fields.createdAt;

/** Order lists are always newest first; only the page and its size are up to the caller. */
public final class OrderPageRequest {

    public static final int MAX_SIZE = 100;

    private OrderPageRequest() {
    }

    public static Pageable newestFirst(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, createdAt));
    }
}
