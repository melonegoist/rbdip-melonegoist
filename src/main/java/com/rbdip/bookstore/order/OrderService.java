package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * God-класс: валидация, расчёт цены, персистентность и "уведомление
 * клиента" смешаны в одном методе. Цель для рефакторинга по SRP в ЛР1.
 */
@Service
public class OrderService {

    private final OrderValidator validator;
    private final PricingCalculator pricingCalculator;
    private final OrderWriter orderWriter;
    private final OrderConfirmationEmail confirmationEmail;

    OrderService(
            OrderValidator validator,
            PricingCalculator pricingCalculator,
            OrderWriter orderWriter,
            OrderConfirmationEmail confirmationEmail) {
        this.validator = validator;
        this.pricingCalculator = pricingCalculator;
        this.orderWriter = orderWriter;
        this.confirmationEmail = confirmationEmail;
    }

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        List<OrderLine> lines = validator.validateAndResolve(request);
        BigDecimal total = pricingCalculator.calculateOrderTotal(
                lines.stream().map(OrderLine::toLineItem).toList(), request.customerType(), request.couponCode());

        Order order = orderWriter.save(request, lines);
        confirmationEmail.send(order, total);
        return order;
    }
}
