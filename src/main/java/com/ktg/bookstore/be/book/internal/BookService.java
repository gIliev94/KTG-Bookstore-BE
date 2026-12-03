package com.ktg.bookstore.be.book.internal;

import com.ktg.bookstore.be.book.api.BookApi;
import com.ktg.bookstore.be.book.api.BookRequest;
import com.ktg.bookstore.be.book.api.BookInfo;
import com.ktg.bookstore.be.common.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class BookService implements BookApi {

    private final BookRepository bookRepository;

    BookService(final BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    @Transactional
    public Book create(final BookRequest request) {
        final var book = new Book(
                request.title().trim(),
                request.author().trim(),
                request.description() != null ? request.description().trim() : null,
                request.price(),
                request.stock(),
                request.coverImageUrl() != null ? request.coverImageUrl().trim() : null,
                request.category().trim()
        );
        return bookRepository.save(book);
    }

    @Transactional
    public Book update(final Long id, final BookRequest request) {
        final var book = getById(id);
        book.updateDetails(
                request.title().trim(),
                request.author().trim(),
                request.description() != null ? request.description().trim() : null,
                request.price(),
                request.stock(),
                request.coverImageUrl() != null ? request.coverImageUrl().trim() : null,
                request.category().trim()
        );
        return book;
    }

    @Transactional(readOnly = true)
    public Book getById(final Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new DomainException.NotFound("Book", id));
    }

    @Transactional(readOnly = true)
    public List<Book> search(final String query, final String category, final int limit, final int offset) {
        return bookRepository.search(query, category, limit, offset);
    }

    @Transactional
    public void delete(final Long id) {
        if (!bookRepository.archiveById(id)) {
            throw new DomainException.NotFound("Book", id);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BookInfo> findSummaryById(final Long id) {
        return bookRepository.findById(id)
                .map(book -> new BookInfo(book.getId(), book.getTitle(), book.getPrice(), book.getStock()));
    }

    @Override
    @Transactional
    public BookInfo reserveStock(final Long bookId, final int quantity) {
        final var book = bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new DomainException.NotFound("Book", bookId));
        if (!book.isAvailable()) {
            throw new DomainException.UnavailableBook(bookId);
        }
        book.deductStock(quantity);
        return new BookInfo(book.getId(), book.getTitle(), book.getPrice(), book.getStock());
    }

    @Override
    @Transactional
    public void releaseStock(final Long bookId, final int quantity) {
        final var book = bookRepository.findByIdForUpdate(bookId)
                .orElseThrow(() -> new DomainException.NotFound("Book", bookId));
        book.restoreStock(quantity);
    }
}
