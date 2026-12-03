package com.ktg.bookstore.be.cart.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UpdateCartItemRequest(
        @Min(0) @Max(100_000) int quantity
) {
}
