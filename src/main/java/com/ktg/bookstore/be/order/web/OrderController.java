package com.ktg.bookstore.be.order.web;

import com.ktg.bookstore.be.order.internal.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Validated
class OrderController {

    private final OrderService orderService;

    OrderController(final OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    OrderResponse placeOrder(
            final Authentication auth,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) final String idempotencyKey
    ) {
        return OrderResponse.from(orderService.placeOrder(auth.getName(), idempotencyKey.trim()));
    }

    @GetMapping("/orders")
    List<OrderResponse> myOrders(final Authentication auth) {
        return orderService.getOrdersForUser(auth.getName()).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @GetMapping("/orders/{id}")
    OrderResponse getOrder(@PathVariable final Long id, final Authentication auth) {
        final boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return OrderResponse.from(orderService.getOrder(id, auth.getName(), isAdmin));
    }

    @GetMapping("/admin/orders")
    @PreAuthorize("hasRole('ADMIN')")
    List<OrderResponse> allOrders() {
        return orderService.getAllOrders().stream()
                .map(OrderResponse::from)
                .toList();
    }

    @PatchMapping("/admin/orders/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    OrderResponse updateStatus(
            @PathVariable final Long id,
            @Valid @RequestBody final UpdateOrderStatusRequest request
    ) {
        return OrderResponse.from(orderService.updateStatus(id, request.status()));
    }
}
