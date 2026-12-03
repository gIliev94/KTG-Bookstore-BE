package com.ktg.bookstore.be.cart.internal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
class CartRepositoryImpl implements CartRepository {

    private final EntityManager em;

    CartRepositoryImpl(final EntityManager em) {
        this.em = em;
    }

    @Override
    public Optional<Cart> findByUsernameWithItems(final String username) {
        return em.createQuery(
                        "SELECT DISTINCT c FROM Cart c LEFT JOIN FETCH c.items WHERE c.username = :username",
                        Cart.class
                )
                .setParameter("username", username)
                .getResultStream()
                .findFirst();
    }

    @Override
    public Optional<Cart> findByUsernameWithItemsForUpdate(final String username) {
        final var cart = em.find(Cart.class, username, LockModeType.PESSIMISTIC_WRITE);
        if (cart != null) {
            Hibernate.initialize(cart.getItems());
        }
        return Optional.ofNullable(cart);
    }

    @Override
    public Cart save(final Cart cart) {
        em.persist(cart);
        return cart;
    }
}
