package com.ktg.bookstore.be.common;

import org.springframework.http.HttpStatus;

public sealed abstract class DomainException extends RuntimeException {

    private final HttpStatus status;

    protected DomainException(final HttpStatus status, final String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public static final class NotFound extends DomainException {
        public NotFound(final String resource, final Object id) {
            super(HttpStatus.NOT_FOUND, resource + " with id '" + id + "' was not found");
        }
    }

    public static final class InsufficientStock extends DomainException {
        public InsufficientStock(final Long bookId, final long requested, final int available) {
            super(HttpStatus.CONFLICT,
                    "Book '" + bookId + "' only has " + available + " copies available (requested " + requested + ")");
        }
    }

    public static final class UnavailableBook extends DomainException {
        public UnavailableBook(final Long bookId) {
            super(HttpStatus.CONFLICT, "Book '" + bookId + "' is no longer available");
        }
    }

    public static final class StockOverflow extends DomainException {
        public StockOverflow(final Long bookId) {
            super(HttpStatus.CONFLICT, "Restocking book '" + bookId + "' would exceed the supported stock limit");
        }
    }

    public static final class EmptyCart extends DomainException {
        public EmptyCart(final String username) {
            super(HttpStatus.BAD_REQUEST, "Cannot place order with empty cart for user '" + username + "'");
        }
    }

    public static final class InvalidIdempotencyKey extends DomainException {
        public InvalidIdempotencyKey() {
            super(HttpStatus.BAD_REQUEST, "A non-blank idempotency key of at most 100 characters is required");
        }
    }

    public static final class InvalidOrderTransition extends DomainException {
        public InvalidOrderTransition(final String currentStatus, final String targetStatus) {
            super(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Cannot transition order from " + currentStatus + " to " + targetStatus);
        }
    }

    public static final class Forbidden extends DomainException {
        public Forbidden(String message) {
            super(HttpStatus.FORBIDDEN, message);
        }
    }
}
