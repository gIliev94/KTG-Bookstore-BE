package com.ktg.bookstore.be.cart.internal;

import java.util.Optional;

interface CartRepository {
    Optional<Cart> findByUsernameWithItems(final String username);

    Optional<Cart> findByUsernameWithItemsForUpdate(final String username);

    Cart save(final Cart cart);
}
