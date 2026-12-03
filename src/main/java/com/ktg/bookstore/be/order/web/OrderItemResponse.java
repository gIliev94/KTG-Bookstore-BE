package com.ktg.bookstore.be.order.web;

import com.ktg.bookstore.be.order.internal.OrderItem;
import java.math.BigDecimal;

public record OrderItemResponse(
        Long bookId,
        String bookTitle,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal
) {
    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getBookId(),
                item.getBookTitle(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getSubtotal()
        );
    }
}
