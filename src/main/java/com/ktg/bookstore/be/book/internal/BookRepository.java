package com.ktg.bookstore.be.book.internal;

import java.util.List;
import java.util.Optional;

interface BookRepository {
    Book save(final Book book);

    Optional<Book> findById(final Long id);

    Optional<Book> findByIdForUpdate(final Long id);

    List<Book> search(final String query, final String category, final int limit, final int offset);

    boolean archiveById(final Long id);
}
