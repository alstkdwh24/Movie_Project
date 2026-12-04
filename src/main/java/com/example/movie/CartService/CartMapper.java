package com.example.movie.CartService;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CartMapper {

    /** 상품의 현재 가격. 상품이 없거나 가격이 없으면 null */
    Integer findProductPrice(@Param("productType") String productType, @Param("productNumber") int productNumber);

    /** 이미 담긴 상품에 수량을 더한다. 더한 값이 maxQuantity를 넘으면 바꾸지 않고 0 */
    int addQuantity(@Param("username") String username, @Param("productType") String productType,
                    @Param("productNumber") int productNumber, @Param("quantity") int quantity,
                    @Param("maxQuantity") int maxQuantity);

    int countItem(@Param("username") String username, @Param("productType") String productType,
                  @Param("productNumber") int productNumber);

    int insertItem(@Param("username") String username, @Param("productType") String productType,
                   @Param("productNumber") int productNumber, @Param("quantity") int quantity);

    /** 본인 줄만 바꾼다. 남의 줄이거나 없으면 0 */
    int updateQuantity(@Param("username") String username, @Param("cartNumber") long cartNumber,
                       @Param("quantity") int quantity);

    /** 본인 줄만 지운다. 남의 줄이거나 없으면 0 */
    int deleteItem(@Param("username") String username, @Param("cartNumber") long cartNumber);

    List<CartItemRow> findItems(@Param("username") String username);
}
