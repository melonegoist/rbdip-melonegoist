package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.order.PricingCalculator.LineItem;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingCalculatorTest {

    private final PricingCalculator calculator = new PricingCalculator();

    @ParameterizedTest
    @CsvSource({
        "10, 10, regular, , 100.00",
        "10, 11, regular, , 104.50",
        "100, 1, vip, , 90.00",
        "100, 1, wholesale, , 85.00",
        "100, 1, , SAVE10, 90.00",
        "100, 1, , SAVE20PERCENT, 80.00",
        "100, 1, unknown, INVALID, 100.00",
        "100, 1, vip, SAVE10, 80.00",
        "100, 11, wholesale, SAVE20PERCENT, 710.60",
        "1000, 1, , , 1000.00",
        "1000.001, 1, , , 980.00",
        "1000.01, 1, , , 980.01",
        "1010, 1, , SAVE10, 1000.00",
        "1200, 1, vip, SAVE10, 1048.60",
        "9.99, 1, , SAVE10, 0.00",
        "-10, 1, , , 0.00",
        "10, -1, , , 0.00",
        "10, 0, , , 0.00",
        "1.005, 1, , , 1.01",
        "1.004, 1, , , 1.00"
    })
    void calculatesTotal(BigDecimal price, int quantity, String customerType, String coupon, BigDecimal expected) {
        BigDecimal total = calculator.calculateOrderTotal(List.of(new LineItem(price, quantity)), customerType, coupon);

        assertThat(total).isEqualTo(expected);
    }

    @Test
    void appliesBulkDiscountOnlyToQualifyingLines() {
        List<LineItem> items = List.of(new LineItem(BigDecimal.TEN, 11), new LineItem(BigDecimal.TEN, 10));

        assertThat(calculator.calculateOrderTotal(items, null, null)).isEqualTo(new BigDecimal("204.50"));
    }

    @Test
    void appliesFixedCouponOnceBeforeCheckingTheCombinedOrderTotal() {
        var first = new LineItem(new BigDecimal("600.00"), 1);
        var second = new LineItem(new BigDecimal("200.00"), 3);

        BigDecimal total = calculator.calculateOrderTotal(List.of(first, second), "vip", "SAVE10");

        assertThat(total).isEqualTo(new BigDecimal("1048.60"));
    }

    @Test
    void roundsOnlyAfterAddingAllLines() {
        LineItem item = new LineItem(new BigDecimal("0.005"), 1);

        assertThat(calculator.calculateOrderTotal(List.of(item, item), null, null)).isEqualTo(new BigDecimal("0.01"));
    }

    @Test
    void returnsZeroForEmptyOrder() {
        assertThat(calculator.calculateOrderTotal(List.of(), null, null)).isEqualTo(new BigDecimal("0.00"));
    }
}
