package com.ktg.bookstore.be.cart.internal;

import com.ktg.bookstore.be.book.api.BookApi;
import com.ktg.bookstore.be.cart.api.CartApi;
import com.ktg.bookstore.be.cart.api.CartSnapshot;
import com.ktg.bookstore.be.cart.api.CartSnapshotItem;
import com.ktg.bookstore.be.common.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class CartService implements CartApi {

    private final CartRepository cartRepository;
    private final BookApi bookApi;

    CartService(final CartRepository cartRepository, final BookApi bookApi) {
        this.cartRepository = cartRepository;
        this.bookApi = bookApi;
    }

    @Transactional
    public CartSnapshot addItem(final String username, final Long bookId, final int quantityToAdd) {
        final var book = bookApi.findSummaryById(bookId)
                .orElseThrow(() -> new DomainException.NotFound("Book", bookId));
        final var cart = getOrCreateCartForUpdate(username);

        final long requestedTotal = (long) cart.getQuantityForBook(bookId) + quantityToAdd;
        if (book.stock() < requestedTotal) {
            throw new DomainException.InsufficientStock(bookId, requestedTotal, book.stock());
        }

        cart.setItemQuantity(bookId, (int) requestedTotal);
        return buildSnapshot(cart);
    }

    @Transactional
    public CartSnapshot updateQuantity(final String username, final Long bookId, final int quantity) {
        final var cart = getOrCreateCartForUpdate(username);
        if (quantity == 0) {
            cart.removeItem(bookId);
            return buildSnapshot(cart);
        }

        final var book = bookApi.findSummaryById(bookId)
                .orElseThrow(() -> new DomainException.NotFound("Book", bookId));
        if (book.stock() < quantity) {
            throw new DomainException.InsufficientStock(bookId, quantity, book.stock());
        }

        cart.setItemQuantity(bookId, quantity);
        return buildSnapshot(cart);
    }

    @Transactional
    public CartSnapshot removeItem(final String username, final Long bookId) {
        final var cart = getOrCreateCartForUpdate(username);
        cart.removeItem(bookId);
        return buildSnapshot(cart);
    }

    @Override
    @Transactional(readOnly = true)
    public CartSnapshot getCartSnapshot(final String username) {
        return cartRepository.findByUsernameWithItems(username)
                .map(this::buildSnapshot)
                .orElseGet(() -> new CartSnapshot(username, java.util.List.of(), BigDecimal.ZERO));
    }

    @Override
    @Transactional
    public CartSnapshot getCartSnapshotForCheckout(final String username) {
        return cartRepository.findByUsernameWithItemsForUpdate(username)
                .map(this::buildSnapshot)
                .orElseGet(() -> new CartSnapshot(username, java.util.List.of(), BigDecimal.ZERO));
    }

    @Override
    @Transactional
    public void clearCart(final String username) {
        cartRepository.findByUsernameWithItemsForUpdate(username)
                .ifPresent(Cart::clear);
    }

    private Cart getOrCreateCartForUpdate(final String username) {
        return cartRepository.findByUsernameWithItemsForUpdate(username)
                .orElseGet(() -> cartRepository.save(new Cart(username)));
    }

    private CartSnapshot buildSnapshot(final Cart cart) {
        final var items = cart.getItems().stream()
                .map(item -> bookApi.findSummaryById(item.getBookId())
                        .map(book -> {
                            final var subtotal = book.price().multiply(BigDecimal.valueOf(item.getQuantity()));
                            return new CartSnapshotItem(
                                    book.id(), book.title(), book.price(), item.getQuantity(), subtotal, true);
                        })
                        .orElseGet(() -> new CartSnapshotItem(
                                item.getBookId(), "Unavailable book", BigDecimal.ZERO,
                                item.getQuantity(), BigDecimal.ZERO, false)))
                .toList();

        final var total = items.stream()
                .map(CartSnapshotItem::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartSnapshot(cart.getUsername(), items, total);
    }
}
