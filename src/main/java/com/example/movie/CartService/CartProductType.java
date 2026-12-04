package com.example.movie.CartService;

/** 장바구니에 담을 수 있는 스토어 상품 종류. 상품이 테이블 세 개에 나뉘어 있어 종류+번호로 가리킨다 */
public enum CartProductType {
    SNACK,  // delicious
    GIFT,   // movie_gifticon
    TICKET; // movie_ticket

    /** 클라이언트가 보낸 값. 모르는 값이면 null(컨트롤러가 400) */
    public static CartProductType parse(String value) {
        if (value == null) {
            return null;
        }
        for (CartProductType type : values()) {
            if (type.name().equals(value)) {
                return type;
            }
        }
        return null;
    }
}
