package com.ktg.bookstore.be.cart.api;

public interface CartApi {
    CartSnapshot getCartSnapshot(final String username);

    CartSnapshot getCartSnapshotForCheckout(final String username);

    void clearCart(final String username);
}
