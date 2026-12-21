package com.brotherselectronics.orderregistration.configs;

import com.brotherselectronics.orderregistration.catalog.services.CategoryService;
import com.brotherselectronics.orderregistration.ordering.services.OrderService;
import com.brotherselectronics.orderregistration.catalog.services.ProductService;
import com.brotherselectronics.orderregistration.identity.services.SystemUserService;
import com.brotherselectronics.orderregistration.inventory.services.InventoryService;
import com.brotherselectronics.orderregistration.payment.services.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Authorization matrix: who may call each endpoint. Services are mocked because only the security
 * decision matters here. "allowed" means the request got past security, whatever the controller
 * answered next (200, 400, 404...); a denied request gets 401 (not logged in) or 403 (wrong profile).
 */
@SpringBootTest
class AuthorizationRulesTest {

    private static final String ANONYMOUS = "ANONYMOUS";

    @Autowired
    private WebApplicationContext context;
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private OrderService orderService;
    @MockitoBean
    private SystemUserService systemUserService;
    @MockitoBean
    private CategoryService categoryService;
    @MockitoBean
    private InventoryService inventoryService;
    @MockitoBean
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @ParameterizedTest(name = "{0} {1} as {2} -> {3}")
    @CsvSource(textBlock = """
            # method, path,                  profile,   expected
            # Identity
            POST,   /users/sign-up,          ANONYMOUS, allowed
            POST,   /users/sign-up,          CUSTOMER,  allowed
            GET,    /users/sign-up,          ANONYMOUS, 401
            POST,   /users/login,            ADMIN,     allowed
            POST,   /users/login,            CUSTOMER,  allowed
            POST,   /users/login,            ANONYMOUS, 401
            GET,    /users,                  ADMIN,     allowed
            GET,    /users,                  CUSTOMER,  403
            GET,    /users,                  ANONYMOUS, 401
            GET,    /users/some-id,          ADMIN,     allowed
            GET,    /users/some-id,          CUSTOMER,  403
            POST,   /users,                  ADMIN,     allowed
            POST,   /users,                  CUSTOMER,  403
            POST,   /users,                  ANONYMOUS, 401
            PUT,    /users/some-id,          ADMIN,     allowed
            PUT,    /users/some-id,          CUSTOMER,  403
            DELETE, /users/some-id,          ADMIN,     allowed
            DELETE, /users/some-id,          CUSTOMER,  403
            # Catalog: /products is read-only for every profile
            GET,    /products,               ADMIN,     allowed
            GET,    /products,               CUSTOMER,  allowed
            GET,    /products,               ANONYMOUS, 401
            GET,    /products/all,           CUSTOMER,  allowed
            GET,    /products/some-id,       CUSTOMER,  allowed
            POST,   /products,               ADMIN,     403
            PUT,    /products/some-id,       ADMIN,     403
            PATCH,  /products/some-id,       ADMIN,     403
            DELETE, /products/some-id,       ADMIN,     403
            # Catalog management: ADMIN only
            GET,    /admin/products,         ADMIN,     allowed
            GET,    /admin/products,         CUSTOMER,  403
            GET,    /admin/products,         ANONYMOUS, 401
            GET,    /admin/products/all,     ADMIN,     allowed
            GET,    /admin/products/all,     CUSTOMER,  403
            GET,    /admin/products/some-id, ADMIN,     allowed
            GET,    /admin/products/some-id, CUSTOMER,  403
            POST,   /admin/products,         ADMIN,     allowed
            POST,   /admin/products,         CUSTOMER,  403
            POST,   /admin/products,         ANONYMOUS, 401
            PUT,    /admin/products/some-id, ADMIN,     allowed
            PUT,    /admin/products/some-id, CUSTOMER,  403
            PATCH,  /admin/products/some-id, ADMIN,     allowed
            PATCH,  /admin/products/some-id, CUSTOMER,  403
            POST,   /admin/products/some-id/deactivate, ADMIN,    allowed
            POST,   /admin/products/some-id/deactivate, CUSTOMER, 403
            POST,   /admin/products/some-id/activate,   ADMIN,    allowed
            POST,   /admin/products/some-id/activate,   CUSTOMER, 403
            # No DELETE: a product is deactivated, never removed
            DELETE, /admin/products/some-id, ADMIN,     405
            GET,    /categories,             CUSTOMER,  allowed
            GET,    /categories/ELETRONIC,   CUSTOMER,  allowed
            GET,    /categories,             ANONYMOUS, 401
            POST,   /categories,             ADMIN,     403
            # Inventory: ADMIN only
            GET,    /admin/inventory?productIds=a, ADMIN,    allowed
            GET,    /admin/inventory?productIds=a, CUSTOMER, 403
            GET,    /admin/inventory/some-id, ADMIN,    allowed
            GET,    /admin/inventory/some-id, CUSTOMER, 403
            GET,    /admin/inventory/some-id, ANONYMOUS, 401
            PATCH,  /admin/inventory/some-id, ADMIN,    allowed
            PATCH,  /admin/inventory/some-id, CUSTOMER, 403
            # Ordering: /orders is the customer's side, /admin/orders reads every order
            POST,   /orders,                 CUSTOMER,  allowed
            POST,   /orders,                 ADMIN,     403
            POST,   /orders,                 ANONYMOUS, 401
            GET,    /orders,                 CUSTOMER,  allowed
            GET,    /orders,                 ADMIN,     403
            GET,    /orders,                 ANONYMOUS, 401
            GET,    /orders/some-id,         CUSTOMER,  allowed
            GET,    /orders/some-id,         ADMIN,     403
            GET,    /admin/orders,           ADMIN,     allowed
            GET,    /admin/orders,           CUSTOMER,  403
            GET,    /admin/orders,           ANONYMOUS, 401
            GET,    /admin/orders/some-id,   ADMIN,     allowed
            GET,    /admin/orders/some-id,   CUSTOMER,  403
            # Orders are never edited or deleted
            PUT,    /orders/some-id,         ADMIN,     403
            DELETE, /orders/some-id,         ADMIN,     403
            # Payment: /payments is the customer's side, /admin/payments reads any payment
            POST,   /payments,               CUSTOMER,  allowed
            POST,   /payments,               ADMIN,     403
            POST,   /payments,               ANONYMOUS, 401
            GET,    /payments/some-id,       CUSTOMER,  allowed
            GET,    /payments/some-id,       ADMIN,     403
            GET,    /payments/some-id,       ANONYMOUS, 401
            GET,    /admin/payments/some-id, ADMIN,     allowed
            GET,    /admin/payments/some-id, CUSTOMER,  403
            GET,    /admin/payments/some-id, ANONYMOUS, 401
            # Payments are never edited or deleted
            PUT,    /payments/some-id,       CUSTOMER,  403
            DELETE, /payments/some-id,       CUSTOMER,  403
            # Documentation
            GET,    /v3/api-docs,            CUSTOMER,  allowed
            GET,    /v3/api-docs,            ANONYMOUS, 401
            # Observability: health is public (probes), the other actuator endpoints are ADMIN only
            GET,    /actuator/health,        ANONYMOUS, allowed
            GET,    /actuator/health/liveness, ANONYMOUS, allowed
            GET,    /actuator/health/readiness, ANONYMOUS, allowed
            GET,    /actuator/metrics,       ANONYMOUS, 401
            GET,    /actuator/metrics,       CUSTOMER,  403
            GET,    /actuator/metrics,       ADMIN,     allowed
            GET,    /actuator/prometheus,    ANONYMOUS, 401
            GET,    /actuator/prometheus,    CUSTOMER,  403
            GET,    /actuator/prometheus,    ADMIN,     allowed
            # Not listed: denied by default
            GET,    /not-mapped,             ADMIN,     403
            GET,    /not-mapped,             ANONYMOUS, 401
            """)
    void authorizationRules(String method, String path, String profile, String expected) throws Exception {
        int status = mockMvc.perform(requestAs(method, path, profile)).andReturn().getResponse().getStatus();

        if ("allowed".equals(expected)) {
            assertThat(status).as("status of %s %s as %s", method, path, profile).isNotIn(401, 403);
        } else {
            assertThat(status).as("status of %s %s as %s", method, path, profile)
                    .isEqualTo(Integer.parseInt(expected));
        }
    }

    private static MockHttpServletRequestBuilder requestAs(String method, String path, String profile) {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), path)
                .contentType(APPLICATION_JSON)
                .content("{}");
        if (ANONYMOUS.equals(profile)) {
            return builder.with(anonymous());
        }
        return builder.with(user("someone").authorities(new SimpleGrantedAuthority(profile)));
    }
}
