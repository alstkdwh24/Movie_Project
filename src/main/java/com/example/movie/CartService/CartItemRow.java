package com.example.movie.CartService;

import lombok.Data;

/** 장바구니 한 줄과 그 상품의 현재 이름·가격(상품 테이블 조인). 상품이 지워졌거나 가격이 없으면 price가 null */
@Data
public class CartItemRow {
    private Long cartNumber;
    private String productType;
    private Integer productNumber;
    private Integer quantity;
    private String productName;
    private Integer price;
}
