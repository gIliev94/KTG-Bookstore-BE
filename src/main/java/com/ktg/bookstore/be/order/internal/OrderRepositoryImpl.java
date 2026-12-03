package com.ktg.bookstore.be.order.internal;

import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
class OrderRepositoryImpl implements OrderRepository {

    private final EntityManager em;

    OrderRepositoryImpl(final EntityManager em) {
        this.em = em;
    }

    @Override
    public Order save(final Order order) {
        em.persist(order);
        return order;
    }

    @Override
    public Optional<Order> findByIdWithItems(final Long id) {
        return em.createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.id = :id",
                        Order.class
                )
                .setParameter("id", id)
                .getResultStream()
                .findFirst();
    }

    @Override
    public Optional<Order> findByUsernameAndIdempotencyKeyWithItems(
            final String username,
            final String idempotencyKey
    ) {
        return em.createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items " +
                                "WHERE o.username = :username AND o.idempotencyKey = :idempotencyKey",
                        Order.class
                )
                .setParameter("username", username)
                .setParameter("idempotencyKey", idempotencyKey)
                .getResultStream()
                .findFirst();
    }

    @Override
    public Optional<Order> findByIdWithItemsForUpdate(final Long id) {
        final var order = em.find(Order.class, id, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (order != null) {
            Hibernate.initialize(order.getItems());
        }
        return Optional.ofNullable(order);
    }

    @Override
    public List<Order> findByUsernameWithItems(final String username) {
        return em.createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.username = :username ORDER BY o.id DESC",
                        Order.class
                )
                .setParameter("username", username)
                .getResultList();
    }

    @Override
    public List<Order> findAllWithItems() {
        return em.createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items ORDER BY o.id DESC",
                        Order.class
                )
                .getResultList();
    }
}
