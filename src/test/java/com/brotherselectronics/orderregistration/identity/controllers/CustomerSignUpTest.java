package com.brotherselectronics.orderregistration.identity.controllers;

import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static java.util.UUID.randomUUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Public customer sign-up, end to end against the real (Testcontainers) MongoDB. */
@SpringBootTest
class CustomerSignUpTest {

    private static final String SIGN_UP = "/users/sign-up";
    private static final String PASSWORD = "s3cret-pass";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository userRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void signUp_createsCustomerWithEncodedPasswordAndLowerCaseEmail() throws Exception {
        String username = unique();
        signUp(username, PASSWORD, "Maria Silva", "Maria." + username + "@Example.COM")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.name").value("Maria Silva"))
                .andExpect(jsonPath("$.email").value("maria." + username + "@example.com"))
                .andExpect(jsonPath("$.authorities", contains("CUSTOMER")))
                .andExpect(jsonPath("$.password").doesNotExist());

        var stored = userRepository.findByUsername(username).orElseThrow();
        assertThat(stored.getPassword()).startsWith("{bcrypt}").doesNotContain(PASSWORD);
    }

    @Test
    void signUp_ignoresAuthoritiesSentByTheCaller() throws Exception {
        String username = unique();
        String body = """
                {"username":"%s","password":"%s","name":"Eve","email":"%s@example.com","authorities":["ADMIN"]}
                """.formatted(username, PASSWORD, username);

        mockMvc.perform(post(SIGN_UP).with(anonymous()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorities", contains("CUSTOMER")));
    }

    @Test
    void signUp_thenTheCustomerCanLogIn() throws Exception {
        String username = unique();
        signUp(username, PASSWORD, "Ana", username + "@example.com").andExpect(status().isCreated());

        mockMvc.perform(post("/users/login").with(httpBasic(username, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
    }

    @Test
    void signUp_whenUsernameIsTaken_thenConflict() throws Exception {
        String username = unique();
        signUp(username, PASSWORD, "Ana", username + "@example.com").andExpect(status().isCreated());

        signUp(username, PASSWORD, "Other", unique() + "@example.com").andExpect(status().isConflict());
    }

    @Test
    void signUp_whenEmailIsTakenWithDifferentCase_thenConflict() throws Exception {
        String email = unique() + "@example.com";
        signUp(unique(), PASSWORD, "Ana", email).andExpect(status().isCreated());

        signUp(unique(), PASSWORD, "Other", email.toUpperCase()).andExpect(status().isConflict());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(textBlock = """
            # case,                 username, password,    name, email
            blank username,         ' ',      s3cret-pass, Ana,  ana@example.com
            password too short,     ana,      1234567,     Ana,  ana@example.com
            blank name,             ana,      s3cret-pass, ' ',  ana@example.com
            invalid e-mail,         ana,      s3cret-pass, Ana,  not-an-email
            """)
    void signUp_whenInvalid_thenBadRequest(String scenario, String username, String password, String name,
                                           String email) throws Exception {
        signUp(username, password, name, email).andExpect(status().isBadRequest());
    }

    /** 37 characters pass @Size(max = 72), but "ç" takes two bytes and BCrypt accepts 72. */
    @Test
    void signUp_whenThePasswordIsOver72Bytes_thenBadRequestOnThePassword() throws Exception {
        signUp(unique(), "ç".repeat(37), "Ana", unique() + "@example.com")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorList[0].field").value("password"));
    }

    @Test
    void signUp_whenThePasswordHasExactly72Bytes_thenTheCustomerCanLogIn() throws Exception {
        String username = unique();
        String password = "ç".repeat(36);
        signUp(username, password, "Ana", username + "@example.com").andExpect(status().isCreated());

        mockMvc.perform(post("/users/login").with(httpBasic(username, password))).andExpect(status().isOk());
    }

    private ResultActions signUp(String username, String password, String name, String email) throws Exception {
        String body = """
                {"username":"%s","password":"%s","name":"%s","email":"%s"}
                """.formatted(username, password, name, email);
        return mockMvc.perform(post(SIGN_UP).with(anonymous()).contentType(APPLICATION_JSON).content(body));
    }

    private static String unique() {
        return "user-" + randomUUID().toString().substring(0, 8);
    }
}
