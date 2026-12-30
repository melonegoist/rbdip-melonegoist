package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class OrderPersistenceTest extends AbstractIntegrationTest {

    @Test
    void reusesCustomerAndKeepsTheSelectedProductWhenNamesAndPricesMatch() {
        createProduct("First edition");
        Long productId = createProduct("Second edition");
        var request = new CreateOrderRequest("Anna Smith", "Main Street", null, null, null,
                List.of(new CreateOrderRequest.Item(productId, null)));

        for (int i = 0; i < 2; i++) {
            var response = restTemplate.postForEntity("/orders", request, Map.class);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        }

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForList("SELECT product_id FROM order_items", Long.class))
                .containsExactly(productId, productId);
        assertThat(jdbcTemplate.queryForList("SELECT quantity FROM order_items", Integer.class))
                .containsExactly(1, 1);
    }

    private Long createProduct(String description) {
        var product = Map.of("name", "Book", "price", "20.00", "description", description);
        var response = restTemplate.postForEntity("/products", product, Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return Long.valueOf(response.getBody().get("id").toString());
    }
}
