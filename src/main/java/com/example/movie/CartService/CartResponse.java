package com.example.movie.CartService;

import java.util.List;

/**
 * 장바구니 응답. 금액은 모두 서버가 상품 테이블 가격으로 계산한 값이다.
 * 상품이 없어졌거나 가격이 빠진 줄은 available=false이고 합계에서 뺀다.
 */
public record CartResponse(List<Item> items, long totalPrice, int totalQuantity) {

    public record Item(long cartNumber, String productType, int productNumber, String name,
                       Integer unitPrice, int quantity, Long lineTotal, boolean available) {
    }

    static CartResponse from(List<CartItemRow> rows) {
        long totalPrice = 0;
        int totalQuantity = 0;
        List<Item> items = new java.util.ArrayList<>(rows.size());
        for (CartItemRow row : rows) {
            boolean available = row.getPrice() != null;
            Long lineTotal = available ? (long) row.getPrice() * row.getQuantity() : null;
            if (available) {
                totalPrice += lineTotal;
                totalQuantity += row.getQuantity();
            }
            items.add(new Item(row.getCartNumber(), row.getProductType(), row.getProductNumber(), row.getProductName(),
                    row.getPrice(), row.getQuantity(), lineTotal, available));
        }
        return new CartResponse(items, totalPrice, totalQuantity);
    }
}
