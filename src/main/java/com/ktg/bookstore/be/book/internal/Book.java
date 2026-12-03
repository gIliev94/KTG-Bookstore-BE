package com.ktg.bookstore.be.book.internal;

import com.ktg.bookstore.be.common.DomainException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "books")
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, precision = 7, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    private String coverImageUrl;

    @Column(nullable = false)
    private String category;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Version
    private Long version;

    protected Book() {
    }

    public Book(final String title, final String author, final String description, final BigDecimal price,
                final int stock, final String coverImageUrl, final String category) {
        this.title = title;
        this.author = author;
        this.description = description;
        this.price = price;
        this.stock = stock;
        this.coverImageUrl = coverImageUrl;
        this.category = category;
    }

    public void updateDetails(final String title, final String author, final String description, final BigDecimal price,
                              final int stock, final String coverImageUrl, final String category) {
        this.title = title;
        this.author = author;
        this.description = description;
        this.price = price;
        this.stock = stock;
        this.coverImageUrl = coverImageUrl;
        this.category = category;
    }

    public void deductStock(final int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (this.stock < quantity) {
            throw new DomainException.InsufficientStock(this.id, quantity, this.stock);
        }
        this.stock -= quantity;
    }

    public void restoreStock(final int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        try {
            this.stock = Math.addExact(this.stock, quantity);
        } catch (final ArithmeticException e) {
            throw new DomainException.StockOverflow(this.id);
        }
    }

    public void archive() {
        this.deletedAt = Instant.now();
    }

    public boolean isAvailable() {
        return deletedAt == null;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }

    public String getCoverImageUrl() {
        return coverImageUrl;
    }

    public String getCategory() {
        return category;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Book other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Book.class.hashCode();
    }
}
