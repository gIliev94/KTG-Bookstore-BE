package com.ktg.bookstore.be.order.internal;

import com.ktg.bookstore.be.common.DomainException;
import com.ktg.bookstore.be.order.api.OrderStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "orders", uniqueConstraints = @UniqueConstraint(
        name = "uk_orders_username_idempotency_key",
        columnNames = {"username", "idempotency_key"}))
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String username;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false)
    private Instant createdAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    public Order(final String username, final String idempotencyKey, final BigDecimal totalAmount) {
        this.username = username;
        this.idempotencyKey = idempotencyKey;
        this.status = OrderStatus.PENDING;
        this.totalAmount = totalAmount;
        this.createdAt = Instant.now();
    }

    public void addItem(final Long bookId, final String bookTitle, final BigDecimal unitPrice, final int quantity) {
        items.add(new OrderItem(this, bookId, bookTitle, unitPrice, quantity));
    }

    public void transitionTo(final OrderStatus targetStatus) {
        if (!this.status.canTransitionTo(targetStatus)) {
            throw new DomainException.InvalidOrderTransition(this.status.name(), targetStatus.name());
        }
        this.status = targetStatus;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Order other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Order.class.hashCode();
    }
}
