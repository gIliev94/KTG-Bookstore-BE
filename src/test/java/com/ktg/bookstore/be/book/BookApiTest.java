package com.ktg.bookstore.be.book;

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
class BookApiTest {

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
    void fullCrudLifecycle_withRoleEnforcement() throws Exception {
        final var createPayload = """
                {
                  "title": "Effective Java",
                  "author": "Joshua Bloch",
                  "description": "Best practices for the Java platform",
                  "price": 45.00,
                  "stock": 10,
                  "coverImageUrl": "https://example.com",
                  "category": "Programming"
                }
                """;

        // 1. Regular user cannot create a book
        mockMvc.perform(post("/api/books")
                        .with(httpBasic("user", "user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isForbidden());

        // 2. Admin creates book
        final String responseBody = mockMvc.perform(post("/api/books")
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Effective Java"))
                .andExpect(jsonPath("$.stock").value(10))
                .andReturn().getResponse().getContentAsString();

        final long bookId = extractId(responseBody);

        // 3. Public GET by ID succeeds
        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author").value("Joshua Bloch"));

        // 4. Admin updates price and stock
        final var updatePayload = """
                {
                  "title": "Effective Java (3rd Edition)",
                  "author": "Joshua Bloch",
                  "description": "Updated for modern Java",
                  "price": 49.99,
                  "stock": 7,
                  "coverImageUrl": "https://example.com",
                  "category": "Programming"
                }
                """;

        mockMvc.perform(put("/api/books/{id}", bookId)
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Effective Java (3rd Edition)"))
                .andExpect(jsonPath("$.price").value(49.99))
                .andExpect(jsonPath("$.stock").value(7));

        // 5. Regular user cannot delete book
        mockMvc.perform(delete("/api/books/{id}", bookId)
                        .with(httpBasic("user", "user")))
                .andExpect(status().isForbidden());

        // 6. Admin deletes book -> subsequent GET returns 404 ProblemDetail
        mockMvc.perform(delete("/api/books/{id}", bookId)
                        .with(httpBasic("admin", "admin")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not Found"));
    }

    @Test
    void searchFiltersByQueryCategoryAndPagination() throws Exception {
        createBook("Clean Code", "Robert Martin", "Software", 35.00, 5);
        createBook("Clean Architecture", "Robert Martin", "Software", 40.00, 8);
        createBook("Dune", "Frank Herbert", "Sci-Fi", 19.99, 12);

        // Filter by author substring + category
        mockMvc.perform(get("/api/books")
                        .param("query", "martin")
                        .param("category", "software"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Clean Code"))
                .andExpect(jsonPath("$[1].title").value("Clean Architecture"));

        // Pagination: limit=1, offset=1 skips first match
        mockMvc.perform(get("/api/books")
                        .param("query", "clean")
                        .param("limit", "1")
                        .param("offset", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Clean Architecture"));
    }

    @Test
    void validationErrorsReturnProblemDetail() throws Exception {
        final var invalidPayload = """
                {
                  "title": "",
                  "author": "Someone",
                  "price": -5.00,
                  "stock": -1,
                  "category": ""
                }
                """;

        mockMvc.perform(post("/api/books")
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Error"))
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.stock").exists());
    }

    private void createBook(final String title, final String author,
                            final String category, final double price, final int stock) throws Exception {
        final var json = """
                {
                  "title": "%s",
                  "author": "%s",
                  "price": %s,
                  "stock": %d,
                  "category": "%s"
                }
                """.formatted(title, author, price, stock, category);

        mockMvc.perform(post("/api/books")
                        .with(httpBasic("admin", "admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated());
    }

    private long extractId(final String json) {
        final var matcher = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(json);
        if (!matcher.find()) {
            throw new IllegalStateException("No id found in JSON: " + json);
        }
        return Long.parseLong(matcher.group(1));
    }
}
