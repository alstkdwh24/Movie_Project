package com.example.movie.CartService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 스토어 장바구니. 호출하는 쪽이 로그인 사용자 이름을 넘기고, 모든 쿼리가 그 사용자 줄만 다룬다 */
@Service
public class CartService {

    public static final int MAX_QUANTITY = 99; // 한 상품(한 줄)에 담을 수 있는 최대 수량. DB CHECK와 같다

    public static final int MAX_PRICE = 10_000_000;

    /** 상품 등록 가격: 비워 두면(NULL) 판매하지 않는 상품, 넣으면 0~MAX_PRICE원 */
    public static boolean validPrice(Integer price) {
        return price == null || (price >= 0 && price <= MAX_PRICE);
    }

    public enum AddResult { ADDED, NOT_FOR_SALE, OVER_LIMIT }

    @Autowired
    private CartMapper cartMapper;

    public CartResponse getCart(String username) {
        return CartResponse.from(cartMapper.findItems(username));
    }

    /** quantity는 1~MAX_QUANTITY로 검사된 값. 이미 담긴 상품이면 수량을 더한다 */
    public AddResult add(String username, CartProductType type, int productNumber, int quantity) {
        if (cartMapper.findProductPrice(type.name(), productNumber) == null) {
            return AddResult.NOT_FOR_SALE; // 없는 상품이거나 가격이 아직 없는 상품
        }
        if (cartMapper.addQuantity(username, type.name(), productNumber, quantity, MAX_QUANTITY) == 1) {
            return AddResult.ADDED;
        }
        if (cartMapper.countItem(username, type.name(), productNumber) > 0) {
            return AddResult.OVER_LIMIT; // 줄은 있는데 더하면 최대 수량을 넘는다
        }
        try {
            cartMapper.insertItem(username, type.name(), productNumber, quantity);
            return AddResult.ADDED;
        } catch (DuplicateKeyException e) {
            // 같은 사용자가 동시에 같은 상품을 담아 다른 요청이 먼저 줄을 만들었다. 그 줄에 더한다
            return cartMapper.addQuantity(username, type.name(), productNumber, quantity, MAX_QUANTITY) == 1
                    ? AddResult.ADDED : AddResult.OVER_LIMIT;
        }
    }

    /** 본인 줄이면 true. 남의 줄이거나 없으면 false */
    public boolean changeQuantity(String username, long cartNumber, int quantity) {
        return cartMapper.updateQuantity(username, cartNumber, quantity) == 1;
    }

    public boolean remove(String username, long cartNumber) {
        return cartMapper.deleteItem(username, cartNumber) == 1;
    }
}
