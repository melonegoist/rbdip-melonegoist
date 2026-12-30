package com.rbdip.bookstore.order;

import com.rbdip.bookstore.purchase.PurchaseHistory;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Long>, PurchaseHistory {

    @Override
    @EntityGraph(attributePaths = {"customer", "items.product"})
    List<Order> findAll();

    @Override
    @Query(value = """
            SELECT EXISTS (
                SELECT 1 FROM orders o
                JOIN customers c ON c.id = o.customer_id
                JOIN order_items i ON i.order_id = o.id
                WHERE i.product_id = :productId
                  AND concat_ws(' ', c.first_name, nullif(c.last_name, '')) = :customerName
            )
            """, nativeQuery = true)
    boolean hasPurchased(Long productId, String customerName);
}
