package com.ktg.bookstore.be.order.internal;

import java.util.List;
import java.util.Optional;

interface OrderRepository {
    Order save(final Order order);

    Optional<Order> findByIdWithItems(final Long id);

    Optional<Order> findByUsernameAndIdempotencyKeyWithItems(final String username, final String idempotencyKey);

    Optional<Order> findByIdWithItemsForUpdate(final Long id);

    List<Order> findByUsernameWithItems(final String username);

    List<Order> findAllWithItems();
}
