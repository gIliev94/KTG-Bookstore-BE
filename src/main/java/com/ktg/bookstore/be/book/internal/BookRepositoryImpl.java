package com.ktg.bookstore.be.book.internal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
class BookRepositoryImpl implements BookRepository {

    private final EntityManager em;

    BookRepositoryImpl(final EntityManager em) {
        this.em = em;
    }

    @Override
    public Book save(final Book book) {
        if (book.getId() == null) {
            em.persist(book);
            return book;
        }
        return em.merge(book);
    }

    @Override
    public Optional<Book> findById(final Long id) {
        return em.createQuery(
                        "SELECT b FROM Book b WHERE b.id = :id AND b.deletedAt IS NULL",
                        Book.class
                )
                .setParameter("id", id)
                .getResultStream()
                .findFirst();
    }

    @Override
    public Optional<Book> findByIdForUpdate(final Long id) {
        final var book = em.find(Book.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (book != null) {
            em.refresh(book, LockModeType.PESSIMISTIC_WRITE);
        }
        return Optional.ofNullable(book);
    }

    @Override
    public List<Book> search(final String query, final String category, final int limit, final int offset) {
        final var sql = new StringBuilder("SELECT b FROM Book b WHERE b.deletedAt IS NULL");

        if (query != null && !query.isBlank()) {
            sql.append(" AND (LOWER(b.title) LIKE :q OR LOWER(b.author) LIKE :q)");
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND LOWER(b.category) = :category");
        }
        sql.append(" ORDER BY b.id ASC");

        final TypedQuery<Book> typedQuery = em.createQuery(sql.toString(), Book.class);

        if (query != null && !query.isBlank()) {
            typedQuery.setParameter("q", "%" + query.trim().toLowerCase() + "%");
        }
        if (category != null && !category.isBlank()) {
            typedQuery.setParameter("category", category.trim().toLowerCase());
        }

        return typedQuery
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    @Override
    public boolean archiveById(final Long id) {
        final var book = findById(id).orElse(null);
        if (book == null) {
            return false;
        }
        book.archive();
        return true;
    }
}
