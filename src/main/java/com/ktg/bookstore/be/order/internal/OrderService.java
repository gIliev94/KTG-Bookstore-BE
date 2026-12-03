package com.ktg.bookstore.be.order.internal;

import com.ktg.bookstore.be.book.api.BookApi;
import com.ktg.bookstore.be.cart.api.CartApi;
import com.ktg.bookstore.be.cart.api.CartSnapshotItem;
import com.ktg.bookstore.be.common.DomainException;
import com.ktg.bookstore.be.order.api.OrderStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartApi cartApi;
    private final BookApi bookApi;

    OrderService(final OrderRepository orderRepository, final CartApi cartApi, final BookApi bookApi) {
        this.orderRepository = orderRepository;
        this.cartApi = cartApi;
        this.bookApi = bookApi;
    }

    @Transactional
    public Order placeOrder(final String username, final String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new DomainException.InvalidIdempotencyKey();
        }

        final var existingOrder = orderRepository
                .findByUsernameAndIdempotencyKeyWithItems(username, idempotencyKey);
        if (existingOrder.isPresent()) {
            return existingOrder.get();
        }

        final var cart = cartApi.getCartSnapshotForCheckout(username);
        final var orderAfterCartLock = orderRepository
                .findByUsernameAndIdempotencyKeyWithItems(username, idempotencyKey);
        if (orderAfterCartLock.isPresent()) {
            return orderAfterCartLock.get();
        }
        if (cart.items().isEmpty()) {
            throw new DomainException.EmptyCart(username);
        }

        final var reservedItems = new ArrayList<ReservedOrderItem>();

        var totalAmount = BigDecimal.ZERO;

        final List<CartSnapshotItem> requestedCartItems = cart.items().stream()
                .sorted(Comparator.comparing(CartSnapshotItem::bookId))
                .toList();
        for (final var item : requestedCartItems) {
            if (!item.available()) {
                throw new DomainException.UnavailableBook(item.bookId());
            }
            final var reservedBook = bookApi.reserveStock(item.bookId(), item.quantity());
            reservedItems.add(new ReservedOrderItem(reservedBook.id(), reservedBook.title(),
                    reservedBook.price(), item.quantity()));
            totalAmount = totalAmount.add(reservedBook.price().multiply(BigDecimal.valueOf(item.quantity())));
        }

        final var order = new Order(username, idempotencyKey, totalAmount);
        for (final var item : reservedItems) {
            order.addItem(item.bookId(), item.title(), item.unitPrice(), item.quantity());
        }
        final var savedOrder = orderRepository.save(order);
        cartApi.clearCart(username);
        return savedOrder;
    }

    @Transactional(readOnly = true)
    public List<Order> getOrdersForUser(final String username) {
        return orderRepository.findByUsernameWithItems(username);
    }

    @Transactional(readOnly = true)
    public Order getOrder(final Long id, final String requester, final boolean isAdmin) {
        final var order = orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> new DomainException.NotFound("Order", id));

        if (!isAdmin && !order.getUsername().equals(requester)) {
            throw new DomainException.Forbidden("You do not have access to order '" + id + "'");
        }
        return order;
    }

    @Transactional(readOnly = true)
    public List<Order> getAllOrders() {
        return orderRepository.findAllWithItems();
    }

    @Transactional
    public Order updateStatus(final Long id, final OrderStatus targetStatus) {
        final var order = orderRepository.findByIdWithItemsForUpdate(id)
                .orElseThrow(() -> new DomainException.NotFound("Order", id));

        order.transitionTo(targetStatus);

        if (targetStatus == OrderStatus.CANCELLED) {
            final List<OrderItem> orderItems = order.getItems().stream()
                    .sorted(Comparator.comparing(OrderItem::getBookId))
                    .toList();
            for (final var item : orderItems) {
                bookApi.releaseStock(item.getBookId(), item.getQuantity());
            }
        }
        return order;
    }

    private record ReservedOrderItem(Long bookId, String title, BigDecimal unitPrice, int quantity) {
    }
}
