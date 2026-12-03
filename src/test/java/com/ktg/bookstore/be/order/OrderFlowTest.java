package com.ktg.bookstore.be.order;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.util.regex.Pattern;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class OrderFlowTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long cleanupBookId;
    private Long cleanupOrderId;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @AfterEach
    void cleanCommittedFixtures() {
        if (cleanupBookId == null && cleanupOrderId == null) {
            return;
        }

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            if (cleanupOrderId != null) {
                jdbcTemplate.update("DELETE FROM order_items WHERE order_id = ?", cleanupOrderId);
                jdbcTemplate.update("DELETE FROM orders WHERE id = ?", cleanupOrderId);
            }

            if (cleanupBookId != null) {
                jdbcTemplate.update("DELETE FROM cart_items WHERE book_id = ?", cleanupBookId);
                jdbcTemplate.update("DELETE FROM carts WHERE username = ?", "user");
                jdbcTemplate.update("DELETE FROM books WHERE id = ?", cleanupBookId);
            }
        });
    }

    @Test
    void fullCheckoutLifecycle_deductsStock_clearsCart_andTransitionsToDelivered() throws Exception {
        final long bookId = createBookAsAdmin("Designing Data-Intensive Applications", 50.00, 4);

        // 1. User adds 3 copies to cart
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 3}
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        // 2. User places order -> 201 Created, status PENDING, total 150.00
        final String orderBody = mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "lifecycle-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(150.00))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andReturn().getResponse().getContentAsString();

        final long orderId = extractId(orderBody);

        // 3. Book stock decreased from 4 -> 1, and user's cart is now empty
        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(1));

        mockMvc.perform(get("/api/cart")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        // 4. Regular user cannot hit admin order endpoints
        mockMvc.perform(get("/api/admin/orders")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isForbidden());

        // 5. Admin transitions PENDING -> SHIPPED -> DELIVERED
        mockMvc.perform(patch("/api/admin/orders/{id}/status", orderId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "SHIPPED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));

        mockMvc.perform(patch("/api/admin/orders/{id}/status", orderId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "DELIVERED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        // 6. Terminal state violation: DELIVERED -> CANCELLED returns 422 Unprocessable Entity
        mockMvc.perform(patch("/api/admin/orders/{id}/status", orderId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CANCELLED"}
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Unprocessable Content"));
    }

    @Test
    void cancellingPendingOrder_restoresBookStock() throws Exception {
        final long bookId = createBookAsAdmin("Patterns of Enterprise Application Architecture", 60.00, 5);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 2}
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        final String orderBody = mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "cancel-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        final long orderId = extractId(orderBody);

        // Stock is 3 after order placement
        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(jsonPath("$.stock").value(3));

        // Admin cancels order -> stock is restored back to 5
        mockMvc.perform(patch("/api/admin/orders/{id}/status", orderId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CANCELLED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(jsonPath("$.stock").value(5));

        mockMvc.perform(patch("/api/admin/orders/{id}/status", orderId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CANCELLED"}
                                """))
                .andExpect(status().isUnprocessableContent());

        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(jsonPath("$.stock").value(5));
    }

    @Test
    void placingOrderWithEmptyCart_returns400() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "empty-cart")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"));
    }

    @Test
    void retryWithSameIdempotencyKeyReturnsOriginalOrder() throws Exception {
        final long bookId = createBookAsAdmin("Reliable Checkout", 12.50, 3);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 2}
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        String firstResponse = mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "retry-safe-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String retryResponse = mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "retry-safe-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertEquals(extractId(firstResponse), extractId(retryResponse));
        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(jsonPath("$.stock").value(1));
    }

    @Test
    void insufficientStockAtCheckoutKeepsCartAndDoesNotCreateOrder() throws Exception {
        final long bookId = createBookAsAdmin("Last Copy", 15.00, 1);
        for (String username : new String[]{"user", "user2"}) {
            mockMvc.perform(post("/api/cart/items")
                            .with(httpBasic(username, username))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"bookId": %d, "quantity": 1}
                                    """.formatted(bookId)))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "first-buyer")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "second-buyer")
                        .with(httpBasic("user2", "user2")))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/cart")
                        .with(httpBasic("user2", "user2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));
        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(jsonPath("$.stock").value(0));
    }

    @Test
    void userCannotReadAnotherUsersOrder() throws Exception {
        final long bookId = createBookAsAdmin("Private Order", 9.99, 2);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 1}
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        final String orderBody = mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "private-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        final long orderId = extractId(orderBody);
        mockMvc.perform(get("/api/orders/{id}", orderId)
                        .with(httpBasic("user2", "user2")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/orders/{id}", orderId)
                        .with(httpBasic("user", "user")))
                .andExpect(status().isOk());
    }

    @Test
    void checkoutUsesCurrentPriceAndOrderKeepsItsPriceSnapshot() throws Exception {
        final long bookId = createBookAsAdmin("Original Title", 12.50, 3);
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 2}
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/books/{id}", bookId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Updated Title",
                                  "author": "Martin Fowler",
                                  "price": 20.00,
                                  "stock": 3,
                                  "category": "Architecture"
                                }
                                """))
                .andExpect(status().isOk());

        final String orderBody = mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "price-snapshot-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(40.00))
                .andReturn().getResponse().getContentAsString();
        final long orderId = extractId(orderBody);

        mockMvc.perform(put("/api/books/{id}", bookId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Later Title",
                                  "author": "Martin Fowler",
                                  "price": 25.00,
                                  "stock": 1,
                                  "category": "Architecture"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/orders/{id}", orderId)
                        .with(httpBasic("user", "user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].bookTitle").value("Updated Title"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(20.00))
                .andExpect(jsonPath("$.totalAmount").value(40.00));
    }

    @Test
    void archivingBookDoesNotBlockPendingOrderCancellation() throws Exception {
        cleanupBookId = createBookAsAdmin("Archived after order", 7.50, 2);
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 1}
                                """.formatted(cleanupBookId)))
                .andExpect(status().isOk());

        final String orderBody = mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "archive-cancel-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        cleanupOrderId = extractId(orderBody);

        mockMvc.perform(delete("/api/books/{id}", cleanupBookId)
                        .with(httpBasic("admin", "admin")))
                .andExpect(status().isNoContent());

        TestTransaction.flagForCommit();
        TestTransaction.end();

        mockMvc.perform(patch("/api/admin/orders/{id}/status", cleanupOrderId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CANCELLED"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/books/{id}", cleanupBookId))
                .andExpect(status().isNotFound());
    }

    private long createBookAsAdmin(final String title, final double price, final int stock) throws Exception {
        final var json = """
                {
                  "title": "%s",
                  "author": "Martin Fowler",
                  "price": %s,
                  "stock": %d,
                  "category": "Architecture"
                }
                """.formatted(title, price, stock);

        final String body = mockMvc.perform(post("/api/books")
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return extractId(body);
    }

    private long extractId(final String json) {
        final var matcher = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(json);
        if (!matcher.find()) {
            throw new IllegalStateException("No id found in JSON: " + json);
        }
        return Long.parseLong(matcher.group(1));
    }
}
