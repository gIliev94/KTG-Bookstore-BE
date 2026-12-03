package com.ktg.bookstore.be.order;

import com.ktg.bookstore.be.book.api.BookRequest;
import com.ktg.bookstore.be.book.internal.Book;
import com.ktg.bookstore.be.book.internal.BookService;
import com.ktg.bookstore.be.cart.internal.CartService;
import com.ktg.bookstore.be.common.DomainException;
import com.ktg.bookstore.be.order.api.OrderStatus;
import com.ktg.bookstore.be.order.internal.OrderService;
import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class OrderConcurrencyTest {

    @Autowired
    private BookService bookService;

    @Autowired
    private CartService cartService;

    @Autowired
    private OrderService orderService;

    @Test
    void simultaneousCheckoutsCannotOversellStock() throws Exception {
        clearUserCarts();
        final var book = createBook("Concurrent stock", 1);
        cartService.addItem("user", book.getId(), 1);
        cartService.addItem("user2", book.getId(), 1);

        final int succeeded = runTogether(ex ->
                        ex instanceof DomainException.InsufficientStock
                                || ex instanceof OptimisticLockException
                                || ex instanceof ObjectOptimisticLockingFailureException,
                () -> orderService.placeOrder("user", "concurrent-user-order"),
                () -> orderService.placeOrder("user2", "concurrent-user2-order")
        );

        assertEquals(1, succeeded);
        assertEquals(0, bookService.getById(book.getId()).getStock());
        final var orders = orderService.getOrdersForUser("user");
        final var secondUserOrders = orderService.getOrdersForUser("user2");
        final long matchingOrders = java.util.stream.Stream.concat(orders.stream(), secondUserOrders.stream())
                .filter(order -> order.getItems().stream().anyMatch(item -> item.getBookId().equals(book.getId())))
                .count();
        assertEquals(1, matchingOrders);
    }

    @Test
    void racingCancellationAndShipmentHasOnlyOneWinner() throws Exception {
        clearUserCarts();
        final var book = createBook("Concurrent status", 2);
        cartService.addItem("user", book.getId(), 1);
        final var order = orderService.placeOrder("user", "status-race-order");

        final int succeeded = runTogether(ex -> ex instanceof DomainException.InvalidOrderTransition,
                () -> orderService.updateStatus(order.getId(), OrderStatus.CANCELLED),
                () -> orderService.updateStatus(order.getId(), OrderStatus.SHIPPED)
        );

        assertEquals(1, succeeded);
        final var savedOrder = orderService.getOrder(order.getId(), "user", false);
        final int expectedStock = savedOrder.getStatus() == OrderStatus.CANCELLED ? 2 : 1;
        assertTrue(savedOrder.getStatus() == OrderStatus.CANCELLED
                || savedOrder.getStatus() == OrderStatus.SHIPPED);
        assertEquals(expectedStock, bookService.getById(book.getId()).getStock());
    }

    @Test
    void simultaneousRetriesWithSameKeyReturnOneOrder() throws Exception {
        clearUserCarts();
        final var book = createBook("Concurrent idempotency", 3);
        cartService.addItem("user", book.getId(), 2);
        final var firstOrderId = new AtomicLong();
        final var secondOrderId = new AtomicLong();

        final int succeeded = runTogether(ex -> {
                    throw new AssertionError("Unexpected concurrent failure", ex);
                },
                () -> firstOrderId.set(orderService.placeOrder("user", "same-key-race").getId()),
                () -> secondOrderId.set(orderService.placeOrder("user", "same-key-race").getId())
        );

        assertEquals(2, succeeded);
        assertEquals(firstOrderId.get(), secondOrderId.get());
        assertEquals(1, bookService.getById(book.getId()).getStock());
    }

    @Test
    void firstCartCreationRaceCanBeRetriedWithoutLosingAnAddition() throws Exception {
        final var book = createBook("First cart race", 10);
        final var username = "cart-race-" + UUID.randomUUID();

        final int succeeded = runTogether(ex -> ex instanceof DataIntegrityViolationException,
                () -> cartService.addItem(username, book.getId(), 1),
                () -> cartService.addItem(username, book.getId(), 1)
        );

        assertTrue(succeeded >= 1);
        if (succeeded == 1) {
            cartService.addItem(username, book.getId(), 1);
        }

        final var cart = cartService.getCartSnapshot(username);
        assertEquals(1, cart.items().size());
        assertEquals(2, cart.items().getFirst().quantity());
    }

    private Book createBook(final String title, final int stock) {
        return bookService.create(new BookRequest(
                title, "Test Author", null, new BigDecimal("10.00"), stock, null, "Tests"));
    }

    private void clearUserCarts() {
        cartService.clearCart("user");
        cartService.clearCart("user2");
    }

    private int runTogether(final Predicate<RuntimeException> expectedFailure,
                            final Runnable... actions) throws Exception {
        final CountDownLatch ready = new CountDownLatch(actions.length);
        final CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(actions.length)) {
            final var futures = Arrays.stream(actions)
                    .map(action -> executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting to start concurrent request");
                        }
                        try {
                            action.run();
                            return true;
                        } catch (RuntimeException ex) {
                            if (expectedFailure.test(ex)) {
                                return false;
                            }
                            throw ex;
                        }
                    }))
                    .toList();

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int succeeded = 0;
            for (final var future : futures) {
                if (future.get(10, TimeUnit.SECONDS)) {
                    succeeded++;
                }
            }
            return succeeded;
        }
    }
}
