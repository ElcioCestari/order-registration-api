package com.brotherselectronics.orderregistration.ordering.domain.entities;

import com.brotherselectronics.orderregistration.shared.domain.entities.BaseEntityImp;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.FieldNameConstants;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * An order a customer placed. Everything in it is decided by the server: who placed it (the login), what each
 * item costs (the catalog), the total and the status. Nothing comes from the request body but product ids and
 * quantities.
 */
@Getter
@ToString
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@FieldNameConstants
@Document("Orders")
// serves GET /orders: one customer's orders, newest first (created by spring.data.mongodb.auto-index-creation)
@CompoundIndex(name = Order.CUSTOMER_NEWEST_FIRST,
        def = "{'" + Order.Fields.customerId + "': 1, '" + Order.Fields.createdAt + "': -1}")
public class Order extends BaseEntityImp {

    public static final String CUSTOMER_NEWEST_FIRST = "customer_newest_first";

    private String customerId;
    private List<OrderItem> items;
    private BigDecimal total;
    private OrderStatus status;
    private Instant createdAt;

    private Order(String id, String customerId, List<OrderItem> items, Instant createdAt) {
        super(id);
        this.customerId = customerId;
        this.items = List.copyOf(items);
        this.total = items.stream().map(OrderItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        this.status = OrderStatus.PENDING_PAYMENT;
        this.createdAt = createdAt;
    }

    /** A new order waits for payment; its total is the sum of the item subtotals. */
    public static Order place(String id, String customerId, List<OrderItem> items, Instant now) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("an order needs at least one item");
        }
        return new Order(id, customerId, items, now);
    }
}
