package com.ktg.bookstore.be.cart.web;

import com.ktg.bookstore.be.cart.internal.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
class CartController {

    private final CartService cartService;

    CartController(final CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    CartResponse getCart(final Authentication auth) {
        return CartResponse.from(cartService.getCartSnapshot(auth.getName()));
    }

    @PostMapping("/items")
    CartResponse addItem(final Authentication auth, @Valid @RequestBody final AddCartItemRequest request) {
        return CartResponse.from(cartService.addItem(auth.getName(), request.bookId(), request.quantity()));
    }

    @PutMapping("/items/{bookId}")
    CartResponse updateQuantity(
            final Authentication auth,
            @PathVariable final Long bookId,
            @Valid @RequestBody final UpdateCartItemRequest request
    ) {
        return CartResponse.from(cartService.updateQuantity(auth.getName(), bookId, request.quantity()));
    }

    @DeleteMapping("/items/{bookId}")
    CartResponse removeItem(final Authentication auth, @PathVariable final Long bookId) {
        return CartResponse.from(cartService.removeItem(auth.getName(), bookId));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearCart(final Authentication auth) {
        cartService.clearCart(auth.getName());
    }
}
