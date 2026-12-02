package com.example.movie;

import com.example.movie.ReservationService.ReservationMapper;
import com.example.movie.ReservationService.ReservationServiceImpl;
import com.example.movie.ReservationService.ReservationService.ExpiryResult;
import com.example.movie.RestController.RestCategoryController;
import com.example.movie.RestController.RestPaymentController;
import com.example.movie.RestController.RestReservation;
import com.example.movie.commandVO.PaymentVO;
import com.example.movie.commandVO.ReservationVO;
import com.example.movie.util.PortOneClient;
import com.example.movie.util.PortOneWebhookVerifier;
import com.example.movie.util.PortOneWebhookVerifierTest;
import com.example.movie.util.PortOneClient.PortOnePayment;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 예약 삭제 본인 확인, 결제 금액 서버 검증, 미결제 예약 만료를 H2(MySQL 모드)와 실제 매퍼 XML로 확인한다.
 * 포트원 조회(PortOneClient)만 목으로 바꾼다. HTTP·스프링 컨텍스트는 거치지 않는다.
 */
class ReservationPaymentSafetyTest {

    // 서버가 만드는 형식(rsv- + UUID). 자동 환불은 이 형식에만 한다
    private static final String RSV_MISMATCH = "rsv-00000000-0000-4000-8000-000000000001";
    private static final String RSV_GONE = "rsv-00000000-0000-4000-8000-000000000002";
    private static final String RSV_USED = "rsv-00000000-0000-4000-8000-000000000003";
    private static final String RSV_WEBHOOK = "rsv-00000000-0000-4000-8000-000000000004";

    private JdbcTemplate jdbc;
    private PortOneClient portOne;
    private RestReservation reservationApi;
    private RestPaymentController paymentApi;
    private RestCategoryController categoryApi;
    private ReservationServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:pay" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(ds);
        // 운영 마이그레이션(docs/sql)과 같은 제약: 활성 예약끼리만 좌석 유니크, 결제 상태, 자동 환불 선점 테이블
        new ResourceDatabasePopulator(new ClassPathResource("sql/reservation_h2.sql")).execute(ds);

        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(ds);
        factoryBean.setMapperLocations(new ClassPathResource("templates/movie/mappers/ReservationMapper.xml"));
        factoryBean.setTypeAliasesPackage("com.example.movie.commandVO");
        ReservationMapper mapper = new SqlSessionTemplate(factoryBean.getObject()).getMapper(ReservationMapper.class);

        portOne = mock(PortOneClient.class);
        service = new ReservationServiceImpl();
        ReflectionTestUtils.setField(service, "reservationMapper", mapper);
        ReflectionTestUtils.setField(service, "portOneClient", portOne);
        ReflectionTestUtils.setField(service, "transactionTemplate",
                new TransactionTemplate(new DataSourceTransactionManager(ds)));

        reservationApi = new RestReservation();
        ReflectionTestUtils.setField(reservationApi, "reservationService", service);
        paymentApi = new RestPaymentController();
        ReflectionTestUtils.setField(paymentApi, "webhookVerifier", new PortOneWebhookVerifier(PortOneWebhookVerifierTest.SECRET));
        ReflectionTestUtils.setField(paymentApi, "reservationService", service);
        categoryApi = new RestCategoryController();
        ReflectionTestUtils.setField(categoryApi, "reservationService", service);
        ReflectionTestUtils.setField(categoryApi, "seatPrice", 1000);
    }

    // ---- 예약 등록 ----

    @Test
    void 예약_등록은_클라이언트가_보낸_사용자와_금액을_무시한다() {
        ReservationVO dto = ReservationVO.builder().movieTitle("영화").moviePlace("강남").movieTime("10:00")
                .movieSeat("A1").username("mallory").reservation_price("1").paymentId("pay-1").build();

        HttpStatus status = HttpStatus.valueOf(categoryApi.createReservation(dto, user("alice")).getStatusCode().value());

        assertThat(status).isEqualTo(HttpStatus.CREATED);
        assertThat(jdbc.queryForMap("select username, reservation_price from reservation_contents"))
                .containsEntry("USERNAME", "alice").containsEntry("RESERVATION_PRICE", "1000");
        // paymentId도 서버가 만든다(이미 결제된 paymentId를 끼워 넣지 못하게)
        assertThat(jdbc.queryForObject("select paymentId from reservation_contents", String.class))
                .startsWith("rsv-").isNotEqualTo("pay-1");
    }

    // ---- 예약 삭제 ----

    @Test
    void 남의_예약은_지울_수_없고_본인_예약은_지워진다() {
        int number = insertReservation("alice", "pay-1", "PENDING", 0);

        assertThat(delete(number, "bob")).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rows("reservation_contents")).isEqualTo(1);

        assertThat(delete(number, "alice")).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(rows("reservation_contents")).isZero();
    }

    @Test
    void 결제가_끝난_예약은_취소로_지워지지_않는다() {
        int number = insertReservation("alice", "pay-1", "PAID", 0);

        assertThat(delete(number, "alice")).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(rows("reservation_contents")).isEqualTo(1);
    }

    // ---- 결제 확정 ----

    @Test
    void 포트원_결제_통화가_원화가_아니면_금액이_같아도_환불하고_410_저장하지_않는다() {
        insertReservation("alice", RSV_MISMATCH, "PENDING", 0);
        when(portOne.getPayment(RSV_MISMATCH)).thenReturn(new PortOnePayment("PAID", 1000, "USD"));

        assertThat(complete(RSV_MISMATCH, "alice")).isEqualTo(HttpStatus.GONE);
        verify(portOne).cancelPayment(eq(RSV_MISMATCH), anyString());
        assertThat(rows("movie_payment")).isZero();
    }

    @Test
    void 포트원_결제_금액이_예약_금액과_다르면_환불하고_410_저장하지_않는다() {
        insertReservation("alice", RSV_MISMATCH, "PENDING", 0);
        when(portOne.getPayment(RSV_MISMATCH)).thenReturn(new PortOnePayment("PAID", 100, "KRW"));

        assertThat(complete(RSV_MISMATCH, "alice")).isEqualTo(HttpStatus.GONE);
        verify(portOne).cancelPayment(eq(RSV_MISMATCH), anyString());
        assertThat(rows("movie_payment")).isZero();
        assertThat(statusOf(RSV_MISMATCH)).isEqualTo("PENDING");
    }

    // ---- 자동 환불 ----

    @Test
    void 결제창에_있는_사이_예약이_만료로_지워졌으면_자동_환불하고_410() {
        // 예약 행은 이미 만료 작업이 지웠고, 포트원에는 결제가 완료돼 있다
        when(portOne.getPayment(RSV_GONE)).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));

        assertThat(complete(RSV_GONE, "alice")).isEqualTo(HttpStatus.GONE);
        verify(portOne).cancelPayment(eq(RSV_GONE), anyString());
        assertThat(rows("movie_payment")).isZero();
    }

    @Test
    void 이미_확정에_쓰인_결제와_서버가_만들지_않은_예전_결제는_환불하지_않는다() {
        jdbc.update("insert into movie_payment(username, paymentId, reservation_price) values ('alice', ?, '1000')", RSV_USED);
        when(portOne.getPayment(anyString())).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));

        assertThat(complete(RSV_USED, "bob")).isEqualTo(HttpStatus.CONFLICT);
        assertThat(complete("12345678", "bob")).isEqualTo(HttpStatus.NOT_FOUND);
        verify(portOne, never()).cancelPayment(anyString(), anyString());
    }

    @Test
    void paymentId에_경로_문자가_있으면_400이고_포트원을_부르지_않는다() {
        assertThat(complete("rsv-x/../" + RSV_USED, "alice")).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(portOne);
    }

    @Test
    void 자동_환불이_실패하면_502() {
        when(portOne.getPayment(RSV_GONE)).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));
        doThrow(new RestClientException("timeout")).when(portOne).cancelPayment(eq(RSV_GONE), anyString());

        assertThat(complete(RSV_GONE, "alice")).isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void 포트원에서_결제가_PAID가_아니면_409() {
        insertReservation("alice", "pay-1", "PENDING", 0);
        when(portOne.getPayment("pay-1")).thenReturn(new PortOnePayment("READY", 1000, "KRW"));

        assertThat(complete("pay-1", "alice")).isEqualTo(HttpStatus.CONFLICT);
        assertThat(rows("movie_payment")).isZero();
    }

    @Test
    void 결제와_금액이_맞으면_201이고_예약은_PAID_결제는_DB_금액으로_저장() {
        insertReservation("alice", "pay-1", "PENDING", 0);
        when(portOne.getPayment("pay-1")).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));

        assertThat(complete("pay-1", "alice")).isEqualTo(HttpStatus.CREATED);
        assertThat(statusOf("pay-1")).isEqualTo("PAID");
        assertThat(jdbc.queryForMap("select username, reservation_price, movie_Seat from movie_payment"))
                .containsEntry("USERNAME", "alice").containsEntry("RESERVATION_PRICE", "1000")
                .containsEntry("MOVIE_SEAT", "A1");

        // 같은 결제를 다시 확정하면 이미 확정됐다고 201로 답하고, 결제 행은 늘지 않는다
        assertThat(complete("pay-1", "alice")).isEqualTo(HttpStatus.CREATED);
        assertThat(rows("movie_payment")).isEqualTo(1);
    }

    @Test
    void 이미_다른_예약에_쓴_결제로는_확정되지_않고_예약은_PENDING으로_남는다() {
        // 예전 데이터처럼 이미 결제 기록이 있는 paymentId로 새 예약이 남아 있는 경우
        insertReservation("bob", "pay-2", "PENDING", 0);
        jdbc.update("insert into movie_payment(username, paymentId, reservation_price) values ('alice', 'pay-2', '1000')");
        when(portOne.getPayment("pay-2")).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));

        assertThat(complete("pay-2", "bob")).isEqualTo(HttpStatus.CONFLICT);
        assertThat(rows("movie_payment")).isEqualTo(1);
        assertThat(statusOf("pay-2")).isEqualTo("PENDING"); // markPaid도 함께 롤백됐는지
    }

    @Test
    void 남의_예약으로_결제_확정하면_404이고_포트원을_부르지_않는다() {
        insertReservation("alice", "pay-1", "PENDING", 0);

        assertThat(complete("pay-1", "bob")).isEqualTo(HttpStatus.NOT_FOUND);
        verify(portOne, never()).getPayment(anyString());
    }

    @Test
    void 로그인하지_않으면_결제_확정은_401() {
        PaymentVO vo = new PaymentVO();
        vo.setPaymentId("pay-1");
        assertThat(paymentApi.completePayment(vo, null).getStatusCode().value()).isEqualTo(401);
    }

    // ---- 웹훅 ----

    @Test
    void 결제_후_창을_닫아도_웹훅으로_확정되고_늦게_온_브라우저_요청도_성공() throws Exception {
        insertReservation("alice", RSV_WEBHOOK, "PENDING", 0);
        when(portOne.getPayment(RSV_WEBHOOK)).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));

        assertThat(webhook("Transaction.Paid", RSV_WEBHOOK, true)).isEqualTo(HttpStatus.OK);
        assertThat(statusOf(RSV_WEBHOOK)).isEqualTo("PAID");
        assertThat(rows("movie_payment")).isEqualTo(1);

        assertThat(complete(RSV_WEBHOOK, "alice")).isEqualTo(HttpStatus.CREATED);
        assertThat(webhook("Transaction.Paid", RSV_WEBHOOK, true)).isEqualTo(HttpStatus.OK); // 재전송돼도 그대로
        assertThat(rows("movie_payment")).isEqualTo(1);
        verify(portOne, never()).cancelPayment(anyString(), anyString());
    }

    @Test
    void 예약이_만료로_지워진_뒤_결제_웹훅이_오면_환불() throws Exception {
        when(portOne.getPayment(RSV_GONE)).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));

        assertThat(webhook("Transaction.Paid", RSV_GONE, true)).isEqualTo(HttpStatus.OK);
        verify(portOne).cancelPayment(eq(RSV_GONE), anyString());
    }

    @Test
    void 웹훅_환불이_실패하면_503으로_재전송을_받는다() throws Exception {
        when(portOne.getPayment(RSV_GONE)).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));
        doThrow(new RestClientException("timeout")).when(portOne).cancelPayment(eq(RSV_GONE), anyString());

        assertThat(webhook("Transaction.Paid", RSV_GONE, true)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void 서명이_틀린_웹훅은_401이고_모르는_type은_무시한다() throws Exception {
        insertReservation("alice", RSV_WEBHOOK, "PENDING", 0);

        assertThat(webhook("Transaction.Paid", RSV_WEBHOOK, false)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(webhook("Transaction.Ready", RSV_WEBHOOK, true)).isEqualTo(HttpStatus.OK);
        verifyNoInteractions(portOne);
        assertThat(statusOf(RSV_WEBHOOK)).isEqualTo("PENDING");
    }

    @Test
    void 웹훅_본문이_64KB를_넘으면_서명_검증_전에_413() throws Exception {
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setContent(new byte[64 * 1024 + 1]);

        assertThat(paymentApi.paymentWebhook(request).getStatusCode().value()).isEqualTo(413);
        verifyNoInteractions(portOne);
    }

    // ---- 결제 내역 ----

    @Test
    void 결제_내역은_로그인한_본인_것만_돌려준다() {
        jdbc.update("insert into movie_payment(username, paymentId, reservation_price) values ('alice', 'pay-a', '1000')");
        jdbc.update("insert into movie_payment(username, paymentId, reservation_price) values ('bob', 'pay-b', '1000')");

        assertThat(paymentApi.payment_report(user("alice")).getBody())
                .extracting(PaymentVO::getPaymentId).containsExactly("pay-a");
        assertThat(paymentApi.payment_report(null).getStatusCode().value()).isEqualTo(401);
    }

    // ---- 미결제 만료 ----

    @Test
    void 기준_시간이_지난_결제_전_예약만_만료된다() {
        insertReservation("alice", "old-pending", "PENDING", 11);
        insertReservation("alice", "new-pending", "PENDING", 5);
        insertReservation("alice", "old-paid", "PAID", 60);

        ExpiryResult result = service.expirePendingReservations(10, 100);

        assertThat(result.released()).isEqualTo(1);
        assertThat(jdbc.queryForList("select paymentId from reservation_contents order by paymentId", String.class))
                .containsExactly("new-pending", "old-paid");
    }

    @Test
    void 만료_작업은_이미_결제된_예약은_지우지_않고_확정하고_조회가_실패하면_남겨_둔다() {
        insertReservation("alice", "rsv-paid", "PENDING", 11);   // 결제 후 창을 닫아 확정 요청이 안 온 예약
        insertReservation("alice", "rsv-unpaid", "PENDING", 11); // 결제하지 않은 예약
        insertReservation("alice", "rsv-error", "PENDING", 11);  // 포트원 조회 실패
        when(portOne.getPayment("rsv-paid")).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));
        when(portOne.getPayment("rsv-unpaid")).thenReturn(null);
        when(portOne.getPayment("rsv-error")).thenThrow(new RestClientException("timeout"));

        ExpiryResult result = service.expirePendingReservations(10, 100);

        assertThat(result).isEqualTo(new ExpiryResult(1, 1, 0, 1));
        assertThat(statusOf("rsv-paid")).isEqualTo("PAID");
        assertThat(rows("movie_payment")).isEqualTo(1);
        assertThat(jdbc.queryForList("select paymentId from reservation_contents order by paymentId", String.class))
                .containsExactly("rsv-error", "rsv-paid");
        assertThat(statusOf("rsv-error")).isEqualTo("PENDING"); // 선점을 풀어 다음 주기에 다시 본다
    }

    @Test
    void 만료_작업도_원화가_아닌_결제는_확정하지_않고_환불한다() {
        insertReservation("alice", RSV_MISMATCH, "PENDING", 11);
        when(portOne.getPayment(RSV_MISMATCH)).thenReturn(new PortOnePayment("PAID", 1000, "USD"));

        ExpiryResult result = service.expirePendingReservations(10, 100);

        assertThat(result.refunded()).isEqualTo(1);
        verify(portOne).cancelPayment(eq(RSV_MISMATCH), anyString());
        assertThat(rows("movie_payment")).isZero();
    }

    // ---- 환불·만료 중복 실행 ----

    @Test
    void 브라우저와_웹훅이_동시에_같은_고아_결제를_환불해도_포트원_취소는_1번() throws Exception {
        when(portOne.getPayment(RSV_GONE)).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));
        doAnswer(inv -> {
            Thread.sleep(100);
            return null;
        }).when(portOne).cancelPayment(eq(RSV_GONE), anyString());

        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HttpStatus>> results = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            boolean browser = i % 2 == 0;
            results.add(pool.submit(() -> {
                start.await();
                return browser ? complete(RSV_GONE, "alice") : webhook("Transaction.Paid", RSV_GONE, true);
            }));
        }
        start.countDown();
        for (Future<HttpStatus> f : results) {
            // 브라우저: 환불됨 410·환불 중 409, 웹훅: 200·환불 중이면 503(포트원이 다시 보냄)
            assertThat(f.get(10, TimeUnit.SECONDS)).isIn(HttpStatus.GONE, HttpStatus.CONFLICT,
                    HttpStatus.OK, HttpStatus.SERVICE_UNAVAILABLE);
        }
        pool.shutdown();

        verify(portOne, times(1)).cancelPayment(eq(RSV_GONE), anyString());
        assertThat(refundStatusOf(RSV_GONE)).isEqualTo("REFUNDED");
        // 웹훅 재전송이 와도 다시 취소하지 않는다
        assertThat(webhook("Transaction.Paid", RSV_GONE, true)).isEqualTo(HttpStatus.OK);
        verify(portOne, times(1)).cancelPayment(eq(RSV_GONE), anyString());
    }

    @Test
    void 자동_환불이_실패하면_REFUND_FAILED로_남고_웹훅_재전송으로_다시_시도한다() throws Exception {
        when(portOne.getPayment(RSV_GONE)).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));
        doThrow(new RestClientException("timeout")).doNothing().when(portOne).cancelPayment(eq(RSV_GONE), anyString());

        assertThat(webhook("Transaction.Paid", RSV_GONE, true)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(refundStatusOf(RSV_GONE)).isEqualTo("REFUND_FAILED");

        assertThat(webhook("Transaction.Paid", RSV_GONE, true)).isEqualTo(HttpStatus.OK);
        assertThat(refundStatusOf(RSV_GONE)).isEqualTo("REFUNDED");
        verify(portOne, times(2)).cancelPayment(eq(RSV_GONE), anyString());
    }

    @Test
    void 만료_작업이_서버_두_대에서_동시에_돌아도_예약마다_한_번만_처리한다() throws Exception {
        for (int i = 0; i < 5; i++) {
            insertReservation("alice", "rsv-exp-" + i, "PENDING", 11);
        }
        when(portOne.getPayment(anyString())).thenAnswer(inv -> {
            Thread.sleep(50);
            return null; // 결제 없음 → 좌석 해제
        });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ExpiryResult>> runs = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            runs.add(pool.submit(() -> {
                start.await();
                return service.expirePendingReservations(10, 100);
            }));
        }
        start.countDown();
        int released = 0;
        for (Future<ExpiryResult> run : runs) {
            released += run.get(10, TimeUnit.SECONDS).released();
        }
        pool.shutdown();

        assertThat(released).isEqualTo(5);
        assertThat(rows("reservation_contents")).isZero();
        for (int i = 0; i < 5; i++) {
            verify(portOne, times(1)).getPayment("rsv-exp-" + i);
        }
    }

    @Test
    void 처리하던_서버가_멈춰_오래_남은_EXPIRING만_다시_처리한다() {
        insertReservation("alice", "rsv-stuck", "EXPIRING", 30);
        insertReservation("alice", "rsv-busy", "EXPIRING", 30);
        jdbc.update("update reservation_contents set status_changed_at = timestampadd(minute, -10, current_timestamp) where paymentId='rsv-stuck'");
        jdbc.update("update reservation_contents set status_changed_at = timestampadd(minute, -1, current_timestamp) where paymentId='rsv-busy'");

        ExpiryResult result = service.expirePendingReservations(10, 100);

        assertThat(result.released()).isEqualTo(1);
        assertThat(jdbc.queryForList("select paymentId from reservation_contents", String.class)).containsExactly("rsv-busy");
        verify(portOne, never()).getPayment("rsv-busy");
    }

    @Test
    void 만료_작업이_확인하는_중에도_결제가_끝났으면_확정된다() {
        insertReservation("alice", "pay-1", "EXPIRING", 11);
        when(portOne.getPayment("pay-1")).thenReturn(new PortOnePayment("PAID", 1000, "KRW"));

        assertThat(complete("pay-1", "alice")).isEqualTo(HttpStatus.CREATED);
        assertThat(statusOf("pay-1")).isEqualTo("PAID");
    }

    // ---- 결제 후 취소 ----

    private static final String RSV_PAID = "rsv-00000000-0000-4000-8000-000000000010";

    @Test
    void 본인_결제_예약을_취소하면_포트원_취소_후_예약과_결제가_CANCELLED() {
        int number = insertPaid("alice", RSV_PAID, "A-1");

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.OK);

        verify(portOne, times(1)).cancelPayment(eq(RSV_PAID), anyString());
        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
        assertThat(paymentStatusOf(RSV_PAID)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("select cancelled_at from movie_payment where paymentId=?", String.class, RSV_PAID))
                .isNotNull();
    }

    @Test
    void 남의_결제_예약은_404_로그인_안_하면_401이고_포트원을_부르지_않는다() {
        int number = insertPaid("alice", RSV_PAID, "A-1");

        assertThat(cancel(number, "bob")).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(reservationApi.cancelPaidReservation(number, null).getStatusCode().value()).isEqualTo(401);
        verifyNoInteractions(portOne);
        assertThat(statusOf(RSV_PAID)).isEqualTo("PAID");
    }

    @Test
    void 결제_전_예약은_결제_후_취소로_취소할_수_없다_409() {
        int number = insertReservation("alice", "pay-1", "PENDING", 0);

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.CONFLICT);
        verifyNoInteractions(portOne);
        assertThat(statusOf("pay-1")).isEqualTo("PENDING");
    }

    @Test
    void 같은_취소_요청이_동시에_10번_와도_포트원_취소는_1번() throws Exception {
        int number = insertPaid("alice", RSV_PAID, "A-1");
        doAnswer(inv -> {
            Thread.sleep(100);
            return null;
        }).when(portOne).cancelPayment(eq(RSV_PAID), anyString());

        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HttpStatus>> results = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return cancel(number, "alice");
            }));
        }
        start.countDown();
        int ok = 0, conflict = 0;
        for (Future<HttpStatus> f : results) {
            HttpStatus status = f.get(10, TimeUnit.SECONDS);
            if (status == HttpStatus.OK) ok++;
            if (status == HttpStatus.CONFLICT) conflict++;
        }
        pool.shutdown();

        verify(portOne, times(1)).cancelPayment(eq(RSV_PAID), anyString());
        assertThat(ok + conflict).isEqualTo(10); // 선점한 1건·끝난 뒤 온 요청은 200, 취소 중에 온 요청은 409
        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
        // 끝난 뒤 다시 보내도 200이고 포트원은 더 부르지 않는다
        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.OK);
        verify(portOne, times(1)).cancelPayment(eq(RSV_PAID), anyString());
    }

    @Test
    void 포트원_취소가_실패하면_502_REFUND_FAILED이고_다시_요청하면_취소된다() {
        int number = insertPaid("alice", RSV_PAID, "A-1");
        doThrow(new RestClientException("timeout")).doNothing().when(portOne).cancelPayment(eq(RSV_PAID), anyString());

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(statusOf(RSV_PAID)).isEqualTo("REFUND_FAILED");
        assertThat(paymentStatusOf(RSV_PAID)).isEqualTo("PAID");

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.OK);
        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
        assertThat(paymentStatusOf(RSV_PAID)).isEqualTo("CANCELLED");
    }

    @Test
    void 포트원_취소_응답이_실패여도_조회해서_이미_취소됐으면_성공으로_본다() {
        int number = insertPaid("alice", RSV_PAID, "A-1");
        doThrow(new RestClientException("already cancelled")).when(portOne).cancelPayment(eq(RSV_PAID), anyString());
        when(portOne.getPayment(RSV_PAID)).thenReturn(new PortOnePayment("CANCELLED", 1000, "KRW"));

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.OK);
        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
    }

    @Test
    void 취소한_좌석은_다시_예약할_수_있다() {
        int number = insertPaid("alice", RSV_PAID, "A-1");
        assertThat(createSeat("bob", "A-1")).isEqualTo(HttpStatus.CONFLICT); // 결제된 좌석은 막힌다

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.OK);

        assertThat(createSeat("bob", "A-1")).isEqualTo(HttpStatus.CREATED);
        assertThat(createSeat("carol", "A-1")).isEqualTo(HttpStatus.CONFLICT); // 새 예약끼리는 여전히 1건
    }

    @Test
    void 취소_웹훅은_포트원에서_취소를_확인하고_여러_번_와도_같은_결과() throws Exception {
        insertPaid("alice", RSV_PAID, "A-1");
        when(portOne.getPayment(RSV_PAID)).thenReturn(new PortOnePayment("CANCELLED", 1000, "KRW"));

        assertThat(webhook("Transaction.Cancelled", RSV_PAID, true)).isEqualTo(HttpStatus.OK);
        String cancelledAt = jdbc.queryForObject("select cancelled_at from movie_payment where paymentId=?", String.class, RSV_PAID);
        assertThat(webhook("Transaction.Cancelled", RSV_PAID, true)).isEqualTo(HttpStatus.OK);

        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
        assertThat(paymentStatusOf(RSV_PAID)).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("select cancelled_at from movie_payment where paymentId=?", String.class, RSV_PAID))
                .isEqualTo(cancelledAt);
        verify(portOne, never()).cancelPayment(anyString(), anyString());
    }

    @Test
    void 부분_취소_웹훅은_좌석을_풀지_않고_조회_실패면_503() throws Exception {
        insertPaid("alice", RSV_PAID, "A-1");
        when(portOne.getPayment(RSV_PAID)).thenReturn(new PortOnePayment("PARTIAL_CANCELLED", 1000, "KRW"))
                .thenThrow(new RestClientException("timeout"));

        assertThat(webhook("Transaction.PartialCancelled", RSV_PAID, true)).isEqualTo(HttpStatus.OK);
        assertThat(statusOf(RSV_PAID)).isEqualTo("PAID");
        assertThat(webhook("Transaction.Cancelled", RSV_PAID, true)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void 결제_내역에_취소_상태와_예약_번호가_나온다() {
        int number = insertPaid("alice", RSV_PAID, "A-1");
        jdbc.update("update reservation_contents set status='REFUND_FAILED' where reservation_number=?", number);

        PaymentVO row = paymentApi.payment_report(user("alice")).getBody().get(0);
        assertThat(row.getReservation_number()).isEqualTo(number);
        assertThat(row.getStatus()).isEqualTo("PAID");
        assertThat(row.getReservation_status()).isEqualTo("REFUND_FAILED");
    }

    // ---- 취소 기한(상영 시작 전까지)·멈춘 취소 재시도 ----

    @Test
    void 상영이_시작된_예약은_취소하면_409이고_포트원을_부르지_않는다() {
        int number = insertPaidAt("alice", RSV_PAID, "A-1", "2020-01-01 10:00");

        org.springframework.http.ResponseEntity<java.util.Map<String, String>> response =
                reservationApi.cancelPaidReservation(number, user("alice"));

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(response.getBody()).containsEntry("status", "SHOW_STARTED")
                .containsEntry("message", "상영 시작 후에는 취소할 수 없습니다");
        verifyNoInteractions(portOne);
        assertThat(statusOf(RSV_PAID)).isEqualTo("PAID");
    }

    @Test
    void 상영_시간에_날짜가_없는_예약은_취소하면_409이고_포트원을_부르지_않는다() {
        int number = insertPaidAt("alice", RSV_PAID, "A-1", "\n10:00\n   ");

        org.springframework.http.ResponseEntity<java.util.Map<String, String>> response =
                reservationApi.cancelPaidReservation(number, user("alice"));

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(response.getBody()).containsEntry("status", "SHOW_TIME_UNKNOWN");
        verifyNoInteractions(portOne);
        assertThat(statusOf(RSV_PAID)).isEqualTo("PAID");
    }

    @Test
    void 포트원_콘솔_취소_웹훅은_상영이_지났어도_반영한다() throws Exception {
        insertPaidAt("alice", RSV_PAID, "A-1", "2020-01-01 10:00");
        when(portOne.getPayment(RSV_PAID)).thenReturn(new PortOnePayment("CANCELLED", 1000, "KRW"));

        assertThat(webhook("Transaction.Cancelled", RSV_PAID, true)).isEqualTo(HttpStatus.OK);
        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
        assertThat(paymentStatusOf(RSV_PAID)).isEqualTo("CANCELLED");
    }

    @Test
    void 기한_전에_실패한_취소는_상영이_지난_뒤에도_다시_시도할_수_있다() {
        int number = insertPaidAt("alice", RSV_PAID, "A-1", "2020-01-01 10:00");
        jdbc.update("update reservation_contents set status='REFUND_FAILED' where reservation_number=?", number);

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.OK);
        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
    }

    @Test
    void 육분_넘게_CANCELLING에_멈춘_예약은_다시_선점해_포트원_1번_호출_후_CANCELLED() {
        int number = insertPaid("alice", RSV_PAID, "A-1");
        jdbc.update("""
                update reservation_contents set status='CANCELLING',
                  status_changed_at=timestampadd(minute, -6, current_timestamp) where reservation_number=?""", number);

        PaymentVO before = paymentApi.payment_report(user("alice")).getBody().get(0);
        assertThat(before.getCancel_stale()).isTrue(); // 화면이 "다시 취소" 버튼을 보인다
        assertThat(before.getStatus_changed_at()).isNotNull();

        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.OK);
        verify(portOne, times(1)).cancelPayment(eq(RSV_PAID), anyString());
        assertThat(statusOf(RSV_PAID)).isEqualTo("CANCELLED");
    }

    @Test
    void 방금_CANCELLING이_된_예약은_다시_선점하지_않는다_409() {
        int number = insertPaid("alice", RSV_PAID, "A-1");
        jdbc.update("update reservation_contents set status='CANCELLING', status_changed_at=current_timestamp where reservation_number=?", number);

        assertThat(paymentApi.payment_report(user("alice")).getBody().get(0).getCancel_stale()).isFalse();
        assertThat(cancel(number, "alice")).isEqualTo(HttpStatus.CONFLICT);
        verifyNoInteractions(portOne);
    }

    @Test
    void 결제_내역은_상영이_지났는지_서버가_판단해_내려준다() {
        insertPaidAt("alice", RSV_PAID, "A-1", "2020-01-01 10:00");
        insertPaidAt("alice", "rsv-00000000-0000-4000-8000-000000000011", "A-2", "2099-12-31 10:00");
        insertPaidAt("alice", "rsv-00000000-0000-4000-8000-000000000012", "A-3", "\n10:00\n");

        assertThat(paymentApi.payment_report(user("alice")).getBody())
                .extracting(PaymentVO::getMovie_Seat, PaymentVO::getShow_started)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("A-1", true),
                        org.assertj.core.groups.Tuple.tuple("A-2", false),
                        org.assertj.core.groups.Tuple.tuple("A-3", true)); // 날짜가 없으면 취소 API도 거부하므로 버튼을 숨긴다
    }

    // ---- 도우미 ----

    private int insertPaid(String username, String paymentId, String seat) {
        return insertPaidAt(username, paymentId, seat, "2099-12-31 10:00");
    }

    private int insertPaidAt(String username, String paymentId, String seat, String movieTime) {
        jdbc.update("""
                insert into reservation_contents(movie_title, movie_place, movie_time, movie_Seat, username,
                  reservation_price, paymentId, status)
                values ('영화', '강남', ?, ?, ?, '1000', ?, 'PAID')""", movieTime, seat, username, paymentId);
        jdbc.update("""
                insert into movie_payment(username, movie_title, movie_time, movie_place, paymentId, reservation_price,
                  movie_Seat, payment_time)
                values (?, '영화', ?, '강남', ?, '1000', ?, current_timestamp)""", username, movieTime, paymentId, seat);
        return jdbc.queryForObject("select reservation_number from reservation_contents where paymentId=?",
                Integer.class, paymentId);
    }

    private HttpStatus createSeat(String username, String seat) {
        ReservationVO dto = ReservationVO.builder().movieTitle("영화").moviePlace("강남").movieTime("2099-12-31 10:00")
                .movieSeat(seat).build();
        return HttpStatus.valueOf(categoryApi.createReservation(dto, user(username)).getStatusCode().value());
    }

    private HttpStatus cancel(int reservationNumber, String username) {
        return HttpStatus.valueOf(reservationApi.cancelPaidReservation(reservationNumber, user(username)).getStatusCode().value());
    }

    private String refundStatusOf(String paymentId) {
        return jdbc.queryForObject("select status from payment_refund where paymentId=?", String.class, paymentId);
    }

    private String paymentStatusOf(String paymentId) {
        return jdbc.queryForObject("select status from movie_payment where paymentId=?", String.class, paymentId);
    }

    private int insertReservation(String username, String paymentId, String status, int minutesAgo) {
        jdbc.update("""
                insert into reservation_contents(movie_title, movie_place, movie_time, movie_Seat, username,
                  reservation_price, paymentId, status, reserved_at)
                values ('영화', '강남', '10:00', ?, ?, '1000', ?, ?, timestampadd(minute, ?, current_timestamp))""",
                paymentId.equals("pay-1") ? "A1" : paymentId, username, paymentId, status, -minutesAgo);
        return jdbc.queryForObject("select reservation_number from reservation_contents where paymentId=?",
                Integer.class, paymentId);
    }

    private HttpStatus delete(int reservationNumber, String username) {
        return HttpStatus.valueOf(reservationApi.reservation_Delete(reservationNumber, user(username)).getStatusCode().value());
    }

    private HttpStatus complete(String paymentId, String username) {
        PaymentVO vo = new PaymentVO();
        vo.setPaymentId(paymentId);
        return HttpStatus.valueOf(paymentApi.completePayment(vo, user(username)).getStatusCode().value());
    }

    private HttpStatus webhook(String type, String paymentId, boolean validSignature) throws Exception {
        String body = """
                {"type":"%s","timestamp":"2026-11-21T00:00:00Z","data":{"storeId":"store-test","paymentId":"%s"}}"""
                .formatted(type, paymentId);
        String id = "msg_" + System.nanoTime();
        String ts = String.valueOf(java.time.Instant.now().getEpochSecond());
        String signature = PortOneWebhookVerifierTest.sign(id, ts, validSignature ? body : body + " ");
        return HttpStatus.valueOf(paymentApi.paymentWebhook(body, id, ts, signature).getStatusCode().value());
    }

    private String statusOf(String paymentId) {
        return jdbc.queryForObject("select status from reservation_contents where paymentId=?", String.class, paymentId);
    }

    private int rows(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private static Principal user(String name) {
        return () -> name;
    }
}
