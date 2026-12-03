package com.ktg.bookstore.be.book.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record BookRequest(
        @NotBlank String title,
        @NotBlank String author,
        String description,
        @NotNull @DecimalMin("0.01") BigDecimal price,
        @Min(0) int stock,
        String coverImageUrl,
        @NotBlank String category
) {
}
