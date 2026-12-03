package com.ktg.bookstore.be.cart;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.regex.Pattern;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class CartFlowTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void unauthenticatedUserCannotAccessCart() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userManagesCartItems_enforcingBookStockLimits() throws Exception {
        final long bookA = createBookAsAdmin("Refactoring", 20.00, 3);
        final long bookB = createBookAsAdmin("Domain-Driven Design", 15.50, 5);

        // 1. Add 2 copies of Book A -> subtotal 40.00, total 40.00
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 2}
                                """.formatted(bookA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(40.00));

        // 2. Add 1 more copy of Book A -> increments to 3 copies (total 60.00)
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 1}
                                """.formatted(bookA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.totalAmount").value(60.00));

        // 3. Adding 1 more exceeds stock (4 > 3) -> 409 Conflict ProblemDetail
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 1}
                                """.formatted(bookA)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"));

        // 4. Add 2 copies of Book B -> total becomes 60.00 + 31.00 = 91.00
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 2}
                                """.formatted(bookB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.totalAmount").value(91.00));

        // 5. Update Book A quantity to 1 -> total becomes 20.00 + 31.00 = 51.00
        mockMvc.perform(put("/api/cart/items/{bookId}", bookA)
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity": 1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(51.00));

        // 6. Setting Book B quantity to 0 removes it from cart
        mockMvc.perform(put("/api/cart/items/{bookId}", bookB)
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity": 0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.totalAmount").value(20.00));

        // 7. Clear entire cart -> 204 No Content, subsequent GET returns empty cart
        mockMvc.perform(delete("/api/cart")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.totalAmount").value(0));
    }

    @Test
    void addingNonExistentBookReturns404() throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": 99999, "quantity": 1}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void cartsAreIsolatedAndDeletedBooksRemainRemovable() throws Exception {
        final long bookId = createBookAsAdmin("Retired Title", 18.00, 2);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId": %d, "quantity": 1}
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/cart")
                        .with(httpBasic("user2", "user2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        mockMvc.perform(delete("/api/books/{id}", bookId)
                        .with(httpBasic("admin", "admin")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].available").value(false));

        mockMvc.perform(post("/api/orders")
                        .header("Idempotency-Key", "deleted-book-order")
                        .with(httpBasic("user", "user")))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/cart/items/{bookId}", bookId)
                        .with(httpBasic("user", "user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    private long createBookAsAdmin(final String title, final double price, final int stock) throws Exception {
        final var json = """
                {
                  "title": "%s",
                  "author": "Test Author",
                  "price": %s,
                  "stock": %d,
                  "category": "Tech"
                }
                """.formatted(title, price, stock);

        final String body = mockMvc.perform(post("/api/books")
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        final var matcher = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(body);
        if (!matcher.find()) {
            throw new IllegalStateException("No id found in JSON: " + body);
        }
        return Long.parseLong(matcher.group(1));
    }
}
