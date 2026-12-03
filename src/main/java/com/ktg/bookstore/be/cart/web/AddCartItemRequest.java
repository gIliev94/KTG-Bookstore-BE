package com.ktg.bookstore.be.cart.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(
        @NotNull @Min(1) Long bookId,
        @Min(1) @Max(100_000) int quantity
) {
}
