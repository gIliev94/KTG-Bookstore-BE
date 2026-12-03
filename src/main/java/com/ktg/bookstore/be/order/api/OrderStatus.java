package com.ktg.bookstore.be.order.api;

public enum OrderStatus {
    PENDING {
        @Override
        public boolean canTransitionTo(final OrderStatus target) {
            return target == SHIPPED || target == CANCELLED;
        }
    },
    SHIPPED {
        @Override
        public boolean canTransitionTo(final OrderStatus target) {
            return target == DELIVERED;
        }
    },
    DELIVERED {
        @Override
        public boolean canTransitionTo(final OrderStatus target) {
            return false;
        }
    },
    CANCELLED {
        @Override
        public boolean canTransitionTo(final OrderStatus target) {
            return false;
        }
    };

    public abstract boolean canTransitionTo(final OrderStatus target);
}
