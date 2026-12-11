package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.ReservationResult;
import com.brotherselectronics.orderregistration.inventory.ReservationResult.Reserved;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.brotherselectronics.orderregistration.testsutils.TestcontainersInitializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BiFunction;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Step 16.3: the experiment behind ADR-0002. The same races run against the production reservation
 * (compensation, {@link StockReservationService}) and against a multi-document transaction
 * ({@link TransactionalStockReservation}, tests only). Both must sell exactly the stock; the time of each race and
 * the transactions that had to run again are printed as {@code ADR-0002 | ...} lines, which the ADR quotes.
 *
 * <p>One warm-up race per approach is discarded, then the approaches alternate race by race, so a slower moment
 * of the machine does not fall on one of them only.
 *
 * <p>Transactions need a replica set, and the MongoDB the other tests share is standalone, like the one in
 * docker-compose.yml. So this class gets its own MongoDB, a one-node replica set, and both approaches race on it.
 */
@SpringBootTest(properties = TestcontainersInitializer.USE_SHARED_MONGODB + "=false")
class ReservationContentionExperimentTest {

    private static final int ORDERS = 50;
    private static final int RACES = 7;

    private static final MongoDBContainer REPLICA_SET =
            new MongoDBContainer(DockerImageName.parse("mongo:6.0")).withReplicaSet();

    static {
        REPLICA_SET.start();
    }

    @DynamicPropertySource
    static void useTheReplicaSet(DynamicPropertyRegistry registry) {
        registry.add("spring.mongodb.uri", () -> REPLICA_SET.getReplicaSetUrl("order-registration-experiment"));
    }

    @Autowired
    private MongoTemplate mongoTemplate;
    @Autowired
    private StockReservationService compensation;
    @Autowired
    private InventoryRepository inventory;
    @Autowired
    private StockReservationRepository reservations;
    @Autowired
    private MongoDatabaseFactory databaseFactory;
    private TransactionalStockReservation transaction;

    @BeforeEach
    void setUp() {
        // guard: the numbers only mean something if the race really runs on the replica set
        assertThat(mongoTemplate.executeCommand("{hello: 1}").getString("setName")).isNotBlank();
        transaction = new TransactionalStockReservation(inventory, reservations, databaseFactory);
    }

    /** The race of step 10: 50 orders of 1 unit for the last 10 units of one product. */
    @Test
    void lastUnits_bothApproachesSellExactlyTheStock() throws Exception {
        Scenario scenario = new Scenario("50 orders x 1 unit, 10 in stock", List.of("p1"), 10, 10);
        experiment(scenario);
    }

    /** Everyone fits, but every order writes the same three stock documents. */
    @Test
    void everyOrderFits_threeProductsEach() throws Exception {
        Scenario scenario = new Scenario("50 orders x 3 products, 100 in stock", List.of("p1", "p2", "p3"), 100, 50);
        experiment(scenario);
    }

    private void experiment(Scenario scenario) throws Exception {
        race(scenario, compensation::reserve, "compensation", true);
        race(scenario, transaction::reserve, "transaction", true);
        transaction.takeRetries();

        List<Long> compensationMs = new ArrayList<>();
        List<Long> transactionMs = new ArrayList<>();
        List<Integer> transactionRetries = new ArrayList<>();
        for (int i = 0; i < RACES; i++) {
            compensationMs.add(race(scenario, compensation::reserve, "compensation", false));
            transactionMs.add(race(scenario, transaction::reserve, "transaction", false));
            transactionRetries.add(transaction.takeRetries());
        }

        report(scenario, "compensation", compensationMs, List.of());
        report(scenario, "transaction", transactionMs, transactionRetries);
    }

    /** One race: every order starts at once. Checks the outcome and answers how long the race took, in ms. */
    private long race(Scenario scenario, BiFunction<String, List<ReservationItem>, ReservationResult> reserve,
                      String approach, boolean warmUp) throws Exception {
        inventory.deleteAll();
        reservations.deleteAll();
        scenario.products().forEach(product -> inventory.setPhysical(product, scenario.stock()));
        List<ReservationItem> items = scenario.products().stream().map(p -> new ReservationItem(p, 1)).toList();
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ReservationResult>> results = new ArrayList<>();
        long elapsed;

        try (ExecutorService pool = Executors.newFixedThreadPool(ORDERS)) {
            for (int i = 0; i < ORDERS; i++) {
                String orderId = approach + "-" + i;
                results.add(pool.submit(() -> {
                    start.await();
                    return reserve.apply(orderId, items);
                }));
            }
            long begin = System.nanoTime();
            start.countDown();
            long reserved = 0;
            for (Future<ReservationResult> result : results) {
                if (result.get() instanceof Reserved) {
                    reserved++;
                }
            }
            elapsed = (System.nanoTime() - begin) / 1_000_000;
            assertThat(reserved).as("%s%s: orders reserved", approach, warmUp ? " (warm-up)" : "")
                    .isEqualTo(scenario.sold());
        }
        int sold = scenario.sold();
        scenario.products().forEach(product -> assertThat(inventory.findById(product)).as(approach)
                .contains(new InventoryItem(product, scenario.stock(), sold, scenario.stock() - sold)));
        return elapsed;
    }

    private static void report(Scenario scenario, String approach, List<Long> ms, List<Integer> retries) {
        List<Long> sorted = ms.stream().sorted().toList();
        String retriesText = retries.isEmpty() ? "-" : "%d total, %s per race".formatted(
                retries.stream().mapToInt(Integer::intValue).sum(), retries);
        // printed, not logged: surefire shows it in the CI log, where the ADR numbers come from
        System.out.printf("ADR-0002 | %s | %s | median %d ms | min %d ms | max %d ms | races %s | retries %s%n",
                scenario.name(), approach, sorted.get(sorted.size() / 2), sorted.getFirst(), sorted.getLast(),
                ms, retriesText);
    }

    /** {@code sold}: how many orders must win, each taking one unit of every product. */
    private record Scenario(String name, List<String> products, int stock, int sold) {
    }
}
