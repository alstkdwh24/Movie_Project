package com.example.movie;

import com.example.movie.RestController.RestCategoryController;
import com.example.movie.ReservationService.ReservationMapper;
import com.example.movie.ReservationService.ReservationServiceImpl;
import com.example.movie.commandVO.ReservationVO;
import org.apache.ibatis.session.SqlSessionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 같은 좌석에 예매 요청 10건이 동시에 들어와도 1건만 저장되고 나머지는 409인지 확인한다.
 * MySQL 대신 H2 메모리 DB(MySQL 모드)에 좌석 유니크 제약(uq_reservation_active_seat: 영화·지점·시간·활성 좌석)을 만들고,
 * 실제 매퍼 XML → 서비스 → 컨트롤러 메서드를 스레드 10개로 동시에 호출한다(HTTP·스프링 컨텍스트는 거치지 않음).
 */
class SeatDuplicateConcurrencyTest {

    private static final int REQUESTS = 10;

    private JdbcTemplate jdbc;
    private RestCategoryController controller;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:seat" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(ds);
        new ResourceDatabasePopulator(new ClassPathResource("sql/reservation_h2.sql")).execute(ds);

        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(ds);
        factoryBean.setMapperLocations(new ClassPathResource("templates/movie/mappers/ReservationMapper.xml"));
        factoryBean.setTypeAliasesPackage("com.example.movie.commandVO"); // 매퍼 XML이 ReservationVO 등 짧은 이름을 쓴다
        SqlSessionFactory factory = factoryBean.getObject();
        // SqlSessionTemplate이 DB 오류를 스프링 예외(DuplicateKeyException)로 바꿔 준다(운영과 같은 경로)
        ReservationMapper mapper = new SqlSessionTemplate(factory).getMapper(ReservationMapper.class);

        ReservationServiceImpl service = new ReservationServiceImpl();
        ReflectionTestUtils.setField(service, "reservationMapper", mapper);
        controller = new RestCategoryController();
        ReflectionTestUtils.setField(controller, "reservationService", service);
        ReflectionTestUtils.setField(controller, "seatPrice", 1000);
    }

    @Test
    void 같은_좌석_동시_요청_10건이면_1건만_저장되고_9건은_409() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HttpStatus>> results = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            ReservationVO dto = seat("user" + i, "pay-" + i, "A1");
            results.add(pool.submit(() -> {
                start.await();
                return HttpStatus.valueOf(controller.createReservation(dto, dto::getUsername).getStatusCode().value());
            }));
        }
        start.countDown();

        int created = 0, conflict = 0;
        for (Future<HttpStatus> f : results) {
            HttpStatus status = f.get(10, TimeUnit.SECONDS);
            if (status == HttpStatus.CREATED) created++;
            else if (status == HttpStatus.CONFLICT) conflict++;
        }
        pool.shutdown();

        System.out.printf("[좌석 동시 예매] 요청 %d건 → 201 %d건, 409 %d건, 저장 %d행%n",
                REQUESTS, created, conflict, countRows());
        assertThat(created).isEqualTo(1);
        assertThat(conflict).isEqualTo(REQUESTS - 1);
        assertThat(countRows()).isEqualTo(1);
    }

    @Test
    void 좌석이_다르면_모두_저장된다() {
        for (int i = 0; i < REQUESTS; i++) {
            // 사용자당 결제 전 좌석 상한(6)이 있어 요청마다 다른 사용자로 보낸다. 좌석 번호는 1부터
            String username = "user" + i;
            assertThat(controller.createReservation(seat(username, "pay-" + i, "B" + (i + 1)), () -> username)
                    .getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);
        }
        assertThat(countRows()).isEqualTo(REQUESTS);
    }

    // ---- 좌석 정규화·지난 상영·결제 전 좌석 상한 ----

    @ParameterizedTest
    @CsvSource({"A-1,A-1", "' a1 ',A-1", "a-01,A-1", "E-10,E-10", "e10,E-10", "B - 3,B-3"})
    void 좌석은_A_숫자_형식으로_맞춰_저장된다(String raw, String stored) {
        assertThat(create("alice", raw, FUTURE)).isEqualTo(HttpStatus.CREATED);
        assertThat(jdbc.queryForObject("select movie_Seat from reservation_contents", String.class)).isEqualTo(stored);
    }

    @Test
    void 표기만_다른_같은_좌석은_중복으로_막힌다() {
        assertThat(create("alice", "A-1", FUTURE)).isEqualTo(HttpStatus.CREATED);
        assertThat(create("bob", "a1", FUTURE)).isEqualTo(HttpStatus.CONFLICT);
        assertThat(create("carol", " A-01 ", FUTURE)).isEqualTo(HttpStatus.CONFLICT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "A", "A-0", "A-100", "AA-1", "1-A", "A-1;", "<b>A-1</b>"})
    void 좌석_형식이_아니면_400이고_저장하지_않는다(String raw) {
        assertThat(create("alice", raw, FUTURE)).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(create("alice", null, FUTURE)).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(countRows()).isZero();
    }

    @Test
    void 지난_상영은_400_날짜가_없는_시간은_거부하지_않는다() {
        assertThat(create("alice", "A-1", "2020-01-01 10:00")).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(create("alice", "A-1", "2020-01-01T10:00:00")).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(countRows()).isZero();

        assertThat(create("alice", "A-1", "\n10:00\n   ")).isEqualTo(HttpStatus.CREATED); // 지금 화면이 보내는 모양
        assertThat(create("alice", "A-2", FUTURE)).isEqualTo(HttpStatus.CREATED);
        // 상영 시간은 저장 값을 바꾸지 않는다(기존 예약과 같은 문자열이어야 좌석 유니크가 맞물린다)
        assertThat(jdbc.queryForList("select movie_time from reservation_contents order by reservation_number", String.class))
                .containsExactly("\n10:00\n   ", FUTURE);
    }

    @Test
    void 결제_전_좌석이_6개면_7번째는_409_결제되거나_지워지면_다시_된다() {
        for (int i = 1; i <= 6; i++) {
            assertThat(create("alice", "C-" + i, FUTURE)).isEqualTo(HttpStatus.CREATED);
        }
        assertThat(create("alice", "C-7", FUTURE)).isEqualTo(HttpStatus.CONFLICT);
        assertThat(create("bob", "C-7", FUTURE)).isEqualTo(HttpStatus.CREATED); // 다른 사용자는 상관없다

        jdbc.update("update reservation_contents set status='PAID' where username='alice' and movie_Seat='C-1'");
        assertThat(create("alice", "C-8", FUTURE)).isEqualTo(HttpStatus.CREATED);
    }

    private static final String FUTURE = "2099-12-31 19:00";

    private HttpStatus create(String username, String rawSeat, String movieTime) {
        ReservationVO dto = seat(username, null, rawSeat);
        dto.setMovieTime(movieTime);
        return HttpStatus.valueOf(controller.createReservation(dto, () -> username).getStatusCode().value());
    }

    private ReservationVO seat(String username, String paymentId, String seat) {
        ReservationVO dto = new ReservationVO();
        dto.setMovieTitle("테스트 영화");
        dto.setMoviePlace("강남점");
        dto.setMovieTime(FUTURE);
        dto.setMovieSeat(seat);
        dto.setUsername(username);
        dto.setReservation_price("12000");
        dto.setPaymentId(paymentId);
        return dto;
    }

    private int countRows() {
        return jdbc.queryForObject("select count(*) from reservation_contents", Integer.class);
    }
}
