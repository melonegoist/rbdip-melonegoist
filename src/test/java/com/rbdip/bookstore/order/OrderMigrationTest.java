package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class OrderMigrationTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void preservesExistingOrdersAndResolvesMissingAndDuplicateProducts() {
        var source = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var jdbc = new JdbcTemplate(source);
        Flyway.configure().dataSource(source).target("1").load().migrate();
        jdbc.update("""
                INSERT INTO orders (customer_full_name, customer_address, customer_phone)
                VALUES ('Anna Smith', 'Main Street', NULL), ('Anna Smith', 'Main Street', NULL),
                       ('Anna Smith', NULL, '123')
                """);
        jdbc.update("INSERT INTO products (name, price) VALUES ('Book', 20), ('Book', 20)");
        jdbc.update("""
                INSERT INTO order_items (order_id, product_name, product_price, quantity)
                VALUES (1, 'Book', 20, 2), (2, 'Book', 15, 1), (3, 'Book', 15, 3)
                """);

        Flyway.configure().dataSource(source).target("2").load().migrate();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForList("""
                SELECT concat_ws('/', c.full_name, c.address, c.phone, p.name, p.price, i.quantity)
                FROM orders o
                JOIN customers c ON c.id = o.customer_id
                JOIN order_items i ON i.order_id = o.id
                JOIN products p ON p.id = i.product_id
                ORDER BY o.id
                """, String.class)).containsExactly(
                "Anna Smith/Main Street/Book/20.00/2",
                "Anna Smith/Main Street/Book/15.00/1",
                "Anna Smith/123/Book/15.00/3");
        assertThat(jdbc.queryForObject("SELECT product_id FROM order_items WHERE id = 1", Long.class)).isEqualTo(1L);
    }
}
