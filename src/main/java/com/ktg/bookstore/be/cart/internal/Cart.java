package com.ktg.bookstore.be.cart.internal;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "carts")
public class Cart {

    @Id
    @Column(length = 100)
    private String username;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartItem> items = new ArrayList<>();

    @Version
    private Long version;

    protected Cart() {
    }

    public Cart(final String username) {
        this.username = username;
    }

    public void setItemQuantity(final Long bookId, final int quantity) {
        if (quantity <= 0) {
            removeItem(bookId);
            return;
        }
        findItemByBookId(bookId).ifPresentOrElse(
                existing -> existing.setQuantity(quantity),
                () -> items.add(new CartItem(this, bookId, quantity))
        );
    }

    public void removeItem(final Long bookId) {
        items.removeIf(item -> item.getBookId().equals(bookId));
    }

    public void clear() {
        items.clear();
    }

    public int getQuantityForBook(final Long bookId) {
        return findItemByBookId(bookId).map(CartItem::getQuantity).orElse(0);
    }

    private java.util.Optional<CartItem> findItemByBookId(final Long bookId) {
        return items.stream().filter(i -> i.getBookId().equals(bookId)).findFirst();
    }

    public String getUsername() {
        return username;
    }

    public List<CartItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Cart other)) return false;
        return username != null && username.equals(other.getUsername());
    }

    @Override
    public int hashCode() {
        return Cart.class.hashCode();
    }
}
