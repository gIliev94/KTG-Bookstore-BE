package com.ktg.bookstore.be.book.web;

import com.ktg.bookstore.be.book.api.BookRequest;
import com.ktg.bookstore.be.book.internal.BookService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/books")
class BookController {

    private final BookService bookService;

    BookController(final BookService bookService) {
        this.bookService = bookService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody final BookRequest request) {
        return BookResponse.from(bookService.create(request));
    }

    @PutMapping("/{id}")
    BookResponse update(@PathVariable final Long id,
                        @Valid @RequestBody final BookRequest request) {
        return BookResponse.from(bookService.update(id, request));
    }

    @GetMapping("/{id}")
    BookResponse getById(@PathVariable final Long id) {
        return BookResponse.from(bookService.getById(id));
    }

    @GetMapping
    List<BookResponse> search(
            @RequestParam(required = false) final String query,
            @RequestParam(required = false) final String category,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) final int limit,
            @RequestParam(defaultValue = "0") @Min(0) final int offset
    ) {
        return bookService.search(query, category, limit, offset).stream()
                .map(BookResponse::from)
                .toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable final Long id) {
        bookService.delete(id);
    }
}
