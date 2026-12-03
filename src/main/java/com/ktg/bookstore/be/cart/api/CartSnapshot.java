package com.ktg.bookstore.be.cart.api;

import java.math.BigDecimal;
import java.util.List;

public record CartSnapshot(
        String username,
        List<CartSnapshotItem> items,
        BigDecimal totalAmount
) {
}
