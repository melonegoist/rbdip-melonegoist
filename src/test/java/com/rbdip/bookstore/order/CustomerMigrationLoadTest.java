package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@DirtiesContext
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "spring.flyway.target=4")
class CustomerMigrationLoadTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void prepareDatabase(DynamicPropertyRegistry registry) {
        var source = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        Flyway.configure().dataSource(source).target("2").load().migrate();
        new JdbcTemplate(source).update("INSERT INTO customers (full_name, address) VALUES ('Anna de Silva', 'Main')");
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private TestRestTemplate api;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @Test
    @Timeout(90)
    void servesOrdersWhileFlywayDropsFullName() throws Exception {
        Long product = jdbc.queryForObject(
                "INSERT INTO products (name, price) VALUES ('Book', 10) RETURNING id", Long.class);
        createAndReadOrder("Anna de Silva", product);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT first_name, last_name FROM customers"))
                .containsEntry("first_name", "Anna").containsEntry("last_name", "de Silva");

        checkDualWrites(product);
        runUnderLoad(product);

        assertThat(jdbc.queryForList("""
                SELECT column_name FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'customers'
                """, String.class)).contains("first_name", "last_name").doesNotContain("full_name");
        createAndReadOrder("Solo", product);
        createAndReadOrder("Иван Петров", product);
        createAndReadOrder("Anna de Silva", product);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(4);
    }

    private void checkDualWrites(Long product) {
        jdbc.update("INSERT INTO customers (full_name, address) VALUES ('Solo', 'Main')");
        assertThat(jdbc.queryForObject("SELECT last_name FROM customers WHERE first_name = 'Solo'", String.class))
                .isEmpty();
        createAndReadOrder("Alex Smith", product);
        assertThat(jdbc.queryForObject("SELECT full_name FROM customers WHERE first_name = 'Alex'", String.class))
                .isEqualTo("Alex Smith");

        jdbc.update("UPDATE customers SET last_name = 'Jones' WHERE first_name = 'Alex'");
        assertThat(jdbc.queryForObject("SELECT full_name FROM customers WHERE first_name = 'Alex'", String.class))
                .isEqualTo("Alex Jones");
        jdbc.update("UPDATE customers SET full_name = 'Alex Smith' WHERE first_name = 'Alex'");
        assertThat(jdbc.queryForObject("SELECT last_name FROM customers WHERE first_name = 'Alex'", String.class))
                .isEqualTo("Smith");
    }

    private void runUnderLoad(Long product) throws Exception {
        var running = new AtomicBoolean(true);
        var ready = new CountDownLatch(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var writer = pool.submit(() -> requestLoop(ready, running, () -> createOrder("Anna de Silva", product)));
            var reader = pool.submit(() -> requestLoop(ready, running, () -> {
                var response = api.getForEntity("/orders", JsonNode.class);
                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(response.getBody()).isNotEmpty();
            }));
            try {
                assertThat(ready.await(20, TimeUnit.SECONDS)).isTrue();
                Flyway.configure().dataSource(dataSource).target("5").load().migrate();
            } finally {
                running.set(false);
            }
            writer.get();
            reader.get();
        }
    }

    private void requestLoop(CountDownLatch ready, AtomicBoolean running, Runnable request) {
        request.run();
        ready.countDown();
        while (running.get()) {
            request.run();
        }
    }

    private void createAndReadOrder(String name, Long product) {
        long id = createOrder(name, product);
        var response = api.getForEntity("/orders", JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).anySatisfy(order -> {
            assertThat(order.path("id").asLong()).isEqualTo(id);
            assertThat(order.path("customerFullName").asText()).isEqualTo(name);
        });
    }

    private long createOrder(String name, Long product) {
        var request = new CreateOrderRequest(name, "Main", null, null, null,
                List.of(new CreateOrderRequest.Item(product, 1)));
        var response = api.postForEntity("/orders", request, JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("id").asLong();
    }
}
