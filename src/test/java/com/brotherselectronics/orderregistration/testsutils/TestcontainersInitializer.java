package com.brotherselectronics.orderregistration.testsutils;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.DockerImageName;

/**
 * Points every Spring Boot test context at throwaway MongoDB and Redis containers,
 * so tests never touch a developer's local database.
 *
 * <p>Registered in {@code src/test/resources/META-INF/spring.factories}, so it applies to
 * {@code @SpringBootTest} and {@code @DataMongoTest} without changing each test class.
 * The containers are started once per JVM and shared by all contexts; Testcontainers
 * removes them when the JVM exits.
 */
public class TestcontainersInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    // Same versions as docker-compose.yml
    private static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:6.0"));
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    static {
        Startables.deepStart(MONGO, REDIS).join();
    }

    /**
     * Set to false (e.g. {@code @SpringBootTest(properties = ...)}) by a test that brings its own MongoDB and
     * registers its URI itself: otherwise the shared container's URI, applied here, would take precedence.
     */
    public static final String USE_SHARED_MONGODB = "tests.shared-mongodb";

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        TestPropertyValues.of(
                "spring.data.redis.host=" + REDIS.getHost(),
                "spring.data.redis.port=" + REDIS.getMappedPort(6379)
        ).applyTo(context.getEnvironment());
        if (context.getEnvironment().getProperty(USE_SHARED_MONGODB, Boolean.class, true)) {
            TestPropertyValues.of("spring.mongodb.uri=" + MONGO.getReplicaSetUrl("order-registration-test"))
                    .applyTo(context.getEnvironment());
        }
    }
}
