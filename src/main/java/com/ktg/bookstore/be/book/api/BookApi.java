package com.ktg.bookstore.be.book.api;

import java.util.Optional;

public interface BookApi {
    Optional<BookInfo> findSummaryById(final Long id);

    BookInfo reserveStock(final Long bookId, final int quantity);

    void releaseStock(final Long bookId, final int quantity);
}
