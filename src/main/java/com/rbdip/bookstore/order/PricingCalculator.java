package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Модуль расчёта цены заказа. Намеренно почти не покрыт тестами и
 * содержит magic numbers / нечитаемые ветвления скидок - цель для
 * характеризационных тестов (ЛР2) и mutation-testing гейта PIT (ЛР5).
 */
@Component
public class PricingCalculator {

    private static final int BULK_QUANTITY_THRESHOLD = 10;
    private static final BigDecimal BULK_FACTOR = new BigDecimal("0.95");
    private static final BigDecimal VIP_FACTOR = new BigDecimal("0.9");
    private static final BigDecimal WHOLESALE_FACTOR = new BigDecimal("0.85");
    private static final BigDecimal COUPON_DISCOUNT = BigDecimal.TEN;
    private static final BigDecimal COUPON_FACTOR = new BigDecimal("0.8");
    private static final BigDecimal LARGE_ORDER_THRESHOLD = new BigDecimal("1000");
    private static final BigDecimal LARGE_ORDER_FACTOR = new BigDecimal("0.98");
    private static final int MONEY_SCALE = 2;

    public record LineItem(BigDecimal price, int quantity) {
        BigDecimal subtotal() {
            BigDecimal amount = price.multiply(BigDecimal.valueOf(quantity));
            return quantity > BULK_QUANTITY_THRESHOLD ? amount.multiply(BULK_FACTOR) : amount;
        }
    }

    public BigDecimal calculateOrderTotal(List<LineItem> items, String customerType, String couponCode) {
        BigDecimal subtotal = items.stream().map(LineItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal customerTotal = applyCustomerDiscount(subtotal, customerType);
        BigDecimal total = applyCoupon(customerTotal, couponCode).max(BigDecimal.ZERO);
        if (total.compareTo(LARGE_ORDER_THRESHOLD) > 0) {
            total = total.multiply(LARGE_ORDER_FACTOR);
        }
        return total.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal applyCustomerDiscount(BigDecimal total, String customerType) {
        return switch (customerType) {
            case "vip" -> total.multiply(VIP_FACTOR);
            case "wholesale" -> total.multiply(WHOLESALE_FACTOR);
            case null, default -> total;
        };
    }

    private BigDecimal applyCoupon(BigDecimal total, String couponCode) {
        return switch (couponCode) {
            case "SAVE10" -> total.subtract(COUPON_DISCOUNT);
            case "SAVE20PERCENT" -> total.multiply(COUPON_FACTOR);
            case null, default -> total;
        };
    }
}
