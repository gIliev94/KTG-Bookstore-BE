package com.ktg.bookstore.be.book.api;

import java.math.BigDecimal;

public record BookInfo(
        Long id,
        String title,
        BigDecimal price,
        int stock
) {
}
