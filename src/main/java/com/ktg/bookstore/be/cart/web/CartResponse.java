package com.ktg.bookstore.be.cart.web;

import com.ktg.bookstore.be.cart.api.CartSnapshot;
import com.ktg.bookstore.be.cart.api.CartSnapshotItem;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(
        String username,
        List<CartSnapshotItem> items,
        BigDecimal totalAmount
) {
    public static CartResponse from(final CartSnapshot snapshot) {
        return new CartResponse(snapshot.username(), snapshot.items(), snapshot.totalAmount());
    }
}
