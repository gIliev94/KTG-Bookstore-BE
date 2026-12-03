package com.ktg.bookstore.be.book.web;

import com.ktg.bookstore.be.book.internal.Book;

import java.math.BigDecimal;

public record BookResponse(
        Long id,
        String title,
        String author,
        String description,
        BigDecimal price,
        int stock,
        String coverImageUrl,
        String category
) {
    public static BookResponse from(final Book book) {
        return new BookResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getDescription(),
                book.getPrice(),
                book.getStock(),
                book.getCoverImageUrl(),
                book.getCategory()
        );
    }
}
