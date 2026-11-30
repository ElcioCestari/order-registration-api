package com.brotherselectronics.orderregistration.shared.services;

import com.brotherselectronics.orderregistration.catalog.services.ProductService;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.identity.services.SystemUserService;
import com.brotherselectronics.orderregistration.ordering.services.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;

import static com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser.Factory.buildAdmin;
import static com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser.Factory.customer;
import static com.brotherselectronics.orderregistration.identity.domain.entities.Role.ADMIN;
import static com.brotherselectronics.orderregistration.identity.domain.entities.Role.CUSTOMER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(SpringExtension.class)
// Boot 4 no longer initializes @Mock/@InjectMocks in Spring tests; MockitoExtension does.
// LENIENT keeps the previous behavior, where unused stubs did not fail the test.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BaseServiceTest {
    @InjectMocks
    private SystemUserService userService;
    @InjectMocks
    private OrderService orderService;

    @InjectMocks
    private ProductService productService;
    private BigDecimal totalValueExpected;
    private String testId;

    @BeforeEach
    void setUp() {
        totalValueExpected = BigDecimal.valueOf(155.75);
        testId = "id teste";
    }

    @Test
    void merge() {

        Order target = Order.builder()
                .payment(false)
                .build();

        Order source = Order.builder()
                .payment(true)
                .orderItens(List.of(new OrderItem()))
                .totalValueOrder(totalValueExpected)
                .build();

        orderService.merge(source, target);

        assertThat(target.getTotalValueOrder()).isEqualTo(totalValueExpected);
        assertTrue(target.isPayment());
        assertThat(target.getOrderItens()).isNotEmpty();
    }

    @Test
    void merge_whenHasId_assertThatItsNotMerged() {

        Order target = Order.builder()
                .payment(false)
                .build();
        target.setId("outro id");

        Order source = Order.builder()
                .payment(true)
                .orderItens(List.of(new OrderItem()))
                .totalValueOrder(totalValueExpected)
                .build();
        source.setId(testId);

        orderService.merge(source, target);

        assertThat(target.getId()).isNotEqualTo(testId);
    }

    @Test
    void testMerge_whenSourceIsNullAndTargetNot_thenAssertThatTargetFieldWillBeNullToo() {
        Product target = Product.builder()
                .description("some name")
                .haveInStock(true)
                .unitPurchasePrice(BigDecimal.valueOf(1000.00))
                .unitPurchaseSale(BigDecimal.valueOf(1500.00))
                .build();
        Product source = Product.builder()
                .description(null)
                .haveInStock(false)
                .unitPurchasePrice(null)
                .unitPurchaseSale(null)
                .build();

        productService.merge(source, target);
        assertThat(target.getDescription()).isNull();
    }

    @Test
    void testMerge_givenSourceWithCollections_thenAssertThatTargetWillBeSameCollections() {
        var target = customer("elcio", "elcio");
        var source = buildAdmin("elcio", "elcio_admin");

        assertThat(target.getAuthorities().stream().findFirst().orElseThrow(RuntimeException::new).toString())
                .hasToString(CUSTOMER.getAuthority());
        assertThat(source.getAuthorities().stream().findFirst().orElseThrow(RuntimeException::new).toString())
                .hasToString(ADMIN.getAuthority());

        userService.merge(source, target);
        assertThat(target.getAuthorities().toString()).hasToString(source.getAuthorities().toString());
        assertThat(target.getAuthorities().stream().findFirst().orElseThrow(RuntimeException::new).toString())
                .hasToString(ADMIN.getAuthority());
    }
}