package com.example.movie.RestController;

import com.example.movie.CartService.CartProductType;
import com.example.movie.CartService.CartResponse;
import com.example.movie.CartService.CartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

/**
 * 내 스토어 장바구니. 로그인한 본인 것만 다룬다(남의 cartNumber는 404).
 * 금액은 클라이언트 값을 받지 않고 서버가 상품 테이블 가격으로 계산한다.
 */
@RestController
@RequestMapping("/api/me/cart")
public class CartRestController {

    @Autowired
    private CartService cartService;

    public record AddRequest(String productType, Integer productNumber, Integer quantity) {
    }

    public record QuantityRequest(Integer quantity) {
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(cartService.getCart(principal.getName()));
    }

    @PostMapping("/items")
    public ResponseEntity<?> add(@RequestBody AddRequest request, Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        CartProductType type = CartProductType.parse(request.productType());
        if (type == null || request.productNumber() == null) {
            return badRequest("상품 정보가 올바르지 않습니다.");
        }
        int quantity = request.quantity() == null ? 1 : request.quantity();
        if (!validQuantity(quantity)) {
            return badRequest(quantityMessage());
        }
        return switch (cartService.add(principal.getName(), type, request.productNumber(), quantity)) {
            case ADDED -> ResponseEntity.ok(cartService.getCart(principal.getName()));
            case NOT_FOR_SALE -> badRequest("지금은 담을 수 없는 상품입니다.");
            case OVER_LIMIT -> badRequest("한 상품은 최대 " + CartService.MAX_QUANTITY + "개까지 담을 수 있습니다.");
        };
    }

    @PatchMapping("/items/{cartNumber}")
    public ResponseEntity<?> changeQuantity(@PathVariable("cartNumber") long cartNumber,
                                            @RequestBody QuantityRequest request, Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (request.quantity() == null || !validQuantity(request.quantity())) {
            return badRequest(quantityMessage());
        }
        if (!cartService.changeQuantity(principal.getName(), cartNumber, request.quantity())) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(cartService.getCart(principal.getName()));
    }

    @DeleteMapping("/items/{cartNumber}")
    public ResponseEntity<Void> remove(@PathVariable("cartNumber") long cartNumber, Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return cartService.remove(principal.getName(), cartNumber)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    private static boolean validQuantity(int quantity) {
        return quantity >= 1 && quantity <= CartService.MAX_QUANTITY;
    }

    private static String quantityMessage() {
        return "수량은 1~" + CartService.MAX_QUANTITY + "개로 정해 주세요.";
    }

    private static ResponseEntity<Map<String, String>> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
