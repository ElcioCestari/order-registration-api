package com.brotherselectronics.orderregistration.configs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import static com.brotherselectronics.orderregistration.identity.Role.ADMIN;
import static com.brotherselectronics.orderregistration.identity.Role.CUSTOMER;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.security.crypto.factory.PasswordEncoderFactories.createDelegatingPasswordEncoder;

/**
 * Users are loaded by {@code MyUserDetailService}; Spring Boot wires it with {@link #passwordEncoder()}
 * into the authentication manager because both are beans.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] ANY_PROFILE = {CUSTOMER.name(), ADMIN.name()};

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                // Rules are listed per endpoint and the first match wins; anything not listed is denied.
                .authorizeHttpRequests(auth -> auth
                        // Spring Boot forwards unhandled errors here; denying it would turn a 500 into a 403
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                        .hasAnyAuthority(ANY_PROFILE)

                        // Observability
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/**").hasAuthority(ADMIN.name())

                        // Identity
                        .requestMatchers(POST, "/users/sign-up").permitAll()
                        .requestMatchers(POST, "/users/login").hasAnyAuthority(ANY_PROFILE)
                        .requestMatchers("/users", "/users/**").hasAuthority(ADMIN.name())

                        // Catalog: /products is read-only for every profile (no cost price); writes and the
                        // cost price live under /admin/products
                        .requestMatchers(GET, "/products", "/products/**").hasAnyAuthority(ANY_PROFILE)
                        .requestMatchers("/admin/products", "/admin/products/**").hasAuthority(ADMIN.name())
                        .requestMatchers(GET, "/categories", "/categories/**").hasAnyAuthority(ANY_PROFILE)

                        // Inventory: stock is managed by the ADMIN only
                        .requestMatchers("/admin/inventory", "/admin/inventory/**").hasAuthority(ADMIN.name())

                        // Ordering: /orders is the customer's side (place, own orders); /admin/orders reads every
                        // order. Orders are never edited or deleted, so PUT/DELETE fall to denyAll.
                        .requestMatchers(POST, "/orders").hasAuthority(CUSTOMER.name())
                        .requestMatchers(GET, "/orders", "/orders/**").hasAuthority(CUSTOMER.name())
                        .requestMatchers(GET, "/admin/orders", "/admin/orders/**").hasAuthority(ADMIN.name())

                        // Payment: /payments is the customer's side (pay, read the payment of an own order);
                        // /admin/payments reads any payment. Payments are never edited or deleted.
                        .requestMatchers(POST, "/payments").hasAuthority(CUSTOMER.name())
                        .requestMatchers(GET, "/payments/**").hasAuthority(CUSTOMER.name())
                        .requestMatchers(GET, "/admin/payments/**").hasAuthority(ADMIN.name())

                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .redirectToHttps(https -> https
                        .requestMatchers(request -> request.getHeader("X-Forwarded-Proto") != null))
                .build();
    }

    @Bean
    public static PasswordEncoder passwordEncoder() {
        return createDelegatingPasswordEncoder();
    }
}
