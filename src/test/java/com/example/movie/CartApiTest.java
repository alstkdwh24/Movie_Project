package com.example.movie;

import com.example.movie.CartService.CartMapper;
import com.example.movie.CartService.CartResponse;
import com.example.movie.CartService.CartService;
import com.example.movie.RestController.CartRestController;
import com.example.movie.RestController.CartRestController.AddRequest;
import com.example.movie.RestController.CartRestController.QuantityRequest;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 장바구니 API: 본인 줄만 다루는지, 금액을 서버가 상품 가격으로 계산하는지, 수량 경계값을 H2(MySQL 모드)와 실제 매퍼 XML로 확인한다.
 * HTTP·스프링 컨텍스트는 거치지 않는다(로그인 여부는 Principal로 넘긴다).
 */
class CartApiTest {

    private static final Principal ALICE = () -> "alice";
    private static final Principal BOB = () -> "bob";

    private JdbcTemplate jdbc;
    private CartRestController api;

    private int popcorn;      // 5,000원
    private int giftCard;     // 30,000원
    private int ticket;       // 12,000원
    private int unpriced;     // 가격 없음(NULL)

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:cart" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(ds);
        new ResourceDatabasePopulator(new ClassPathResource("sql/cart_h2.sql")).execute(ds);

        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(ds);
        factoryBean.setMapperLocations(new ClassPathResource("templates/movie/mappers/CartMapper.xml"));
        CartMapper mapper = new SqlSessionTemplate(factoryBean.getObject()).getMapper(CartMapper.class);

        CartService service = new CartService();
        ReflectionTestUtils.setField(service, "cartMapper", mapper);
        api = new CartRestController();
        ReflectionTestUtils.setField(api, "cartService", service);

        jdbc.update("insert into delicious (delicious_name, price) values ('팝콘(중)', 5000)");
        popcorn = jdbc.queryForObject("select max(delicious_number) from delicious", Integer.class);
        jdbc.update("insert into delicious (delicious_name, price) values ('준비 중 콤보', null)");
        unpriced = jdbc.queryForObject("select max(delicious_number) from delicious", Integer.class);
        jdbc.update("insert into movie_gifticon (Gifticon_name, price) values ('기프트카드 3만원', 30000)");
        giftCard = jdbc.queryForObject("select max(Gifticon_number) from movie_gifticon", Integer.class);
        jdbc.update("insert into movie_ticket (movie_ticket_name, price) values ('일반 관람권', 12000)");
        ticket = jdbc.queryForObject("select max(movie_ticket_number) from movie_ticket", Integer.class);
    }

    // ---------- 권한 ----------

    @Test
    void 로그인하지_않으면_모든_API가_401() {
        assertThat(api.getCart(null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(api.add(new AddRequest("SNACK", popcorn, 1), null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(api.changeQuantity(1L, new QuantityRequest(2), null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(api.remove(1L, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(cartRows()).isZero();
    }

    @Test
    void 남의_장바구니_줄은_수정_삭제할_수_없고_목록에도_안_보인다() {
        long aliceLine = addAndGetCartNumber(ALICE, "SNACK", popcorn, 2);

        assertThat(api.changeQuantity(aliceLine, new QuantityRequest(50), BOB).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(api.remove(aliceLine, BOB).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(api.getCart(BOB).getBody().items()).isEmpty();

        assertThat(jdbc.queryForObject("select quantity from store_cart where cart_number = ?", Integer.class, aliceLine))
                .isEqualTo(2);
    }

    @Test
    void 담기_목록_빼기() {
        long line = addAndGetCartNumber(ALICE, "TICKET", ticket, 1);
        assertThat(api.getCart(ALICE).getBody().items()).hasSize(1);

        assertThat(api.remove(line, ALICE).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(api.getCart(ALICE).getBody().items()).isEmpty();
        assertThat(api.remove(line, ALICE).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---------- 금액 ----------

    @Test
    void 합계는_상품_테이블_가격으로_서버가_계산한다() {
        api.add(new AddRequest("SNACK", popcorn, 3), ALICE);    // 15,000
        api.add(new AddRequest("GIFT", giftCard, 1), ALICE);    // 30,000
        api.add(new AddRequest("TICKET", ticket, 2), ALICE);    // 24,000

        CartResponse cart = api.getCart(ALICE).getBody();
        assertThat(cart.totalPrice()).isEqualTo(69_000);
        assertThat(cart.totalQuantity()).isEqualTo(6);
        CartResponse.Item snack = cart.items().stream().filter(i -> i.productType().equals("SNACK")).findFirst().orElseThrow();
        assertThat(snack.unitPrice()).isEqualTo(5000);
        assertThat(snack.lineTotal()).isEqualTo(15_000);
        assertThat(snack.name()).isEqualTo("팝콘(중)");

        // 담은 뒤 상품 가격이 바뀌면 다음 조회부터 바뀐 가격으로 계산한다(장바구니에 가격을 저장하지 않는다)
        jdbc.update("update delicious set price = 6000 where delicious_number = ?", popcorn);
        assertThat(api.getCart(ALICE).getBody().totalPrice()).isEqualTo(72_000);
    }

    @Test
    void 가격이_없거나_없는_상품은_담을_수_없다() {
        assertThat(api.add(new AddRequest("SNACK", unpriced, 1), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(api.add(new AddRequest("SNACK", 999_999, 1), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(api.add(new AddRequest("COUPON", popcorn, 1), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(api.add(new AddRequest("SNACK", null, 1), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(cartRows()).isZero();
    }

    @Test
    void 담은_뒤_가격이_빠진_상품은_판매_종료로_보이고_합계에서_빠진다() {
        api.add(new AddRequest("SNACK", popcorn, 2), ALICE);
        api.add(new AddRequest("TICKET", ticket, 1), ALICE);
        jdbc.update("update delicious set price = null where delicious_number = ?", popcorn);

        CartResponse cart = api.getCart(ALICE).getBody();
        assertThat(cart.items()).hasSize(2);
        assertThat(cart.totalPrice()).isEqualTo(12_000);
        assertThat(cart.totalQuantity()).isEqualTo(1);
        CartResponse.Item snack = cart.items().stream().filter(i -> i.productType().equals("SNACK")).findFirst().orElseThrow();
        assertThat(snack.available()).isFalse();
        assertThat(snack.lineTotal()).isNull();
    }

    // ---------- 수량 경계값 ----------

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 100})
    void 범위_밖_수량은_담기_400(int quantity) {
        assertThat(api.add(new AddRequest("SNACK", popcorn, quantity), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(cartRows()).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 99})
    void 경계_안_수량은_담긴다(int quantity) {
        assertThat(api.add(new AddRequest("SNACK", popcorn, quantity), ALICE).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(api.getCart(ALICE).getBody().totalQuantity()).isEqualTo(quantity);
    }

    @Test
    void 수량을_안_보내면_1개() {
        api.add(new AddRequest("SNACK", popcorn, null), ALICE);
        assertThat(api.getCart(ALICE).getBody().totalQuantity()).isEqualTo(1);
    }

    @Test
    void 같은_상품을_다시_담으면_합치고_99개를_넘으면_400() {
        api.add(new AddRequest("SNACK", popcorn, 60), ALICE);
        assertThat(api.add(new AddRequest("SNACK", popcorn, 39), ALICE).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cartRows()).isEqualTo(1);
        assertThat(api.getCart(ALICE).getBody().totalQuantity()).isEqualTo(99);

        assertThat(api.add(new AddRequest("SNACK", popcorn, 1), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(api.getCart(ALICE).getBody().totalQuantity()).isEqualTo(99);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 100})
    void 수량_변경도_1에서_99까지만(int quantity) {
        long line = addAndGetCartNumber(ALICE, "SNACK", popcorn, 5);
        assertThat(api.changeQuantity(line, new QuantityRequest(quantity), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(api.changeQuantity(line, new QuantityRequest(null), ALICE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(api.getCart(ALICE).getBody().totalQuantity()).isEqualTo(5);
    }

    @Test
    void 수량_변경은_새_값으로_바꾸고_금액을_다시_계산한다() {
        long line = addAndGetCartNumber(ALICE, "SNACK", popcorn, 5);
        ResponseEntity<?> response = api.changeQuantity(line, new QuantityRequest(99), ALICE);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((CartResponse) response.getBody()).totalPrice()).isEqualTo(99 * 5000L);
        assertThat(api.changeQuantity(line, new QuantityRequest(1), ALICE).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(api.getCart(ALICE).getBody().totalPrice()).isEqualTo(5000);
    }

    private long addAndGetCartNumber(Principal user, String type, int productNumber, int quantity) {
        assertThat(api.add(new AddRequest(type, productNumber, quantity), user).getStatusCode()).isEqualTo(HttpStatus.OK);
        return jdbc.queryForObject("select cart_number from store_cart where username = ? and product_type = ? and product_number = ?",
                Long.class, user.getName(), type, productNumber);
    }

    private int cartRows() {
        return jdbc.queryForObject("select count(*) from store_cart", Integer.class);
    }
}
