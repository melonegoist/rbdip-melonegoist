package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.rbdip.bookstore.purchase.PurchaseHistory;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

class OrderQueriesTest extends AbstractIntegrationTest {

    @Autowired
    private PurchaseHistory purchaseHistory;

    @Test
    void listsEachOrderOnceAndKeepsItsOwnItems() {
        Long first = product("First");
        Long second = product("Second");
        order("Anna Smith", new CreateOrderRequest.Item(first, 2), new CreateOrderRequest.Item(second, 1));
        order("Alex", new CreateOrderRequest.Item(second, 3));

        var response = restTemplate.getForEntity("/orders", JsonNode[].class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).extracting(row -> row.path("customerFullName").asText())
                .containsExactlyInAnyOrder("Anna Smith", "Alex");
        assertThat(response.getBody()).anySatisfy(row -> {
            assertThat(row.path("customerFullName").asText()).isEqualTo("Anna Smith");
            assertThat(row.path("items")).extracting(item -> item.path("productName").asText())
                    .containsExactly("First", "Second");
            assertThat(row.path("items")).extracting(item -> item.path("quantity").asInt())
                    .containsExactly(2, 1);
        });
    }

    @Test
    void checksTheRequestedProductAndCustomerWithoutRestrictingReviews() {
        Long book = product("Book");
        Long other = product("Other");
        order("Anna de Silva", new CreateOrderRequest.Item(book, 1));

        assertThat(purchaseHistory.hasPurchased(book, "Anna de Silva")).isTrue();
        assertThat(purchaseHistory.hasPurchased(other, "Anna de Silva")).isFalse();
        assertThat(purchaseHistory.hasPurchased(book, "Alex")).isFalse();
        assertThat(purchaseHistory.hasPurchased(book, null)).isFalse();

        String path = "/products/{id}/reviews";
        var response = restTemplate.postForEntity(path, Map.of("rating", 5), JsonNode.class, book);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        var reviews = restTemplate.getForObject(path, JsonNode[].class, book);
        assertThat(reviews).singleElement().satisfies(review -> {
            assertThat(review.path("authorName").asText()).isEqualTo("anonymous");
            assertThat(review.path("rating").asInt()).isEqualTo(5);
        });
    }

    private Long product(String name) {
        var response = restTemplate.postForEntity("/products", Map.of("name", name, "price", "20.00"), JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("id").asLong();
    }

    private void order(String name, CreateOrderRequest.Item... items) {
        var request = new CreateOrderRequest(name, "Main Street", null, null, null, List.of(items));
        var response = restTemplate.postForEntity("/orders", request, JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }
}
