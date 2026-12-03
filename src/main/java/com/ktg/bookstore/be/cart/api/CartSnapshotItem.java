package com.ktg.bookstore.be.cart.api;

import java.math.BigDecimal;

public record CartSnapshotItem(
        Long bookId,
        String title,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal,
        boolean available
) {
}
