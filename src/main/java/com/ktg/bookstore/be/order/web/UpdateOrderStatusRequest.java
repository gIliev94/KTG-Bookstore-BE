package com.ktg.bookstore.be.order.web;

import com.ktg.bookstore.be.order.api.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(
        @NotNull OrderStatus status
) {
}
