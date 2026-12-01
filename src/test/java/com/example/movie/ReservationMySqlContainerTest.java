package com.example.movie;

import com.example.movie.ReservationService.ReservationMapper;
import com.example.movie.ReservationService.ReservationServiceImpl;
import com.example.movie.RestController.RestCategoryController;
import com.example.movie.RestController.RestReservation;
import com.example.movie.commandVO.ReservationVO;
import com.example.movie.util.PortOneClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 실제 MySQL 8에서 좌석 동시 예약과 취소 후 재예약을 확인한다(H2는 생성 컬럼·NULL 유니크·잠금이 MySQL과 다를 수 있다).
 * 테이블은 마이그레이션 전 모양에 docs/sql 파일을 순서대로 실행해 만든다 → 마이그레이션 SQL도 함께 확인된다.
 * Docker가 없으면 건너뛴다. 포트원은 목.
 */
@Testcontainers(disabledWithoutDocker = true)
class ReservationMySqlContainerTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0");

    private static DriverManagerDataSource ds;

    private JdbcTemplate jdbc;
    private RestCategoryController categoryApi;
    private RestReservation reservationApi;

    @BeforeAll
    static void migrate() {
        ds = new DriverManagerDataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        new ResourceDatabasePopulator(
                new ClassPathResource("sql/mysql_base_before_20261121.sql"),
                new FileSystemResource("docs/sql/20261121_reservation_status.sql"),
                new FileSystemResource("docs/sql/20261201_reservation_cancel.sql")).execute(ds);
    }

    @BeforeEach
    void setUp() throws Exception {
        // 컨테이너는 클래스에서 한 번만 띄운다. 테스트마다 다른 좌석·사용자를 써서 서로 겹치지 않게 한다
        jdbc = new JdbcTemplate(ds);

        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(ds);
        factoryBean.setMapperLocations(new ClassPathResource("templates/movie/mappers/ReservationMapper.xml"));
        factoryBean.setTypeAliasesPackage("com.example.movie.commandVO");
        ReservationMapper mapper = new SqlSessionTemplate(factoryBean.getObject()).getMapper(ReservationMapper.class);

        ReservationServiceImpl service = new ReservationServiceImpl();
        ReflectionTestUtils.setField(service, "reservationMapper", mapper);
        ReflectionTestUtils.setField(service, "portOneClient", mock(PortOneClient.class)); // 취소 성공
        ReflectionTestUtils.setField(service, "transactionTemplate", new TransactionTemplate(new DataSourceTransactionManager(ds)));

        categoryApi = new RestCategoryController();
        ReflectionTestUtils.setField(categoryApi, "reservationService", service);
        ReflectionTestUtils.setField(categoryApi, "seatPrice", 1000);
        reservationApi = new RestReservation();
        ReflectionTestUtils.setField(reservationApi, "reservationService", service);
    }

    @Test
    void 같은_좌석_동시_요청_10건이면_1건만_저장된다() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HttpStatus>> results = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String username = "user" + i;
            results.add(pool.submit(() -> {
                start.await();
                return create(username, "A-1");
            }));
        }
        start.countDown();
        int created = 0, conflict = 0;
        for (Future<HttpStatus> f : results) {
            HttpStatus status = f.get(30, TimeUnit.SECONDS);
            if (status == HttpStatus.CREATED) created++;
            if (status == HttpStatus.CONFLICT) conflict++;
        }
        pool.shutdown();

        assertThat(created).isEqualTo(1);
        assertThat(conflict).isEqualTo(9);
        assertThat(jdbc.queryForObject("select count(*) from reservation_contents", Integer.class)).isEqualTo(1);
    }

    @Test
    void 결제된_좌석을_취소하면_같은_좌석을_다시_예약할_수_있다() {
        assertThat(create("alice", "B-2")).isEqualTo(HttpStatus.CREATED);
        Integer number = jdbc.queryForObject("select reservation_number from reservation_contents where username='alice'", Integer.class);
        String paymentId = jdbc.queryForObject("select paymentId from reservation_contents where username='alice'", String.class);
        // 결제 확정 상태를 만든다(확정 흐름은 H2 테스트가 본다)
        jdbc.update("update reservation_contents set status='PAID' where reservation_number=?", number);
        jdbc.update("insert into movie_payment(username, paymentId, reservation_price, movie_Seat, payment_time) values ('alice', ?, '1000', 'B-2', now())", paymentId);
        assertThat(create("bob", "B-2")).isEqualTo(HttpStatus.CONFLICT);

        assertThat(reservationApi.cancelPaidReservation(number, () -> "alice").getStatusCode().value()).isEqualTo(200);

        assertThat(jdbc.queryForObject("select active_seat from reservation_contents where reservation_number=?", String.class, number)).isNull();
        assertThat(create("bob", "B-2")).isEqualTo(HttpStatus.CREATED);
        assertThat(create("carol", "b2")).isEqualTo(HttpStatus.CONFLICT); // 표기만 다른 같은 좌석
        assertThat(jdbc.queryForObject("select status from movie_payment where paymentId=?", String.class, paymentId)).isEqualTo("CANCELLED");
    }

    private HttpStatus create(String username, String seat) {
        ReservationVO dto = ReservationVO.builder().movieTitle("영화").moviePlace("강남").movieTime("2099-12-31 19:00")
                .movieSeat(seat).build();
        return HttpStatus.valueOf(categoryApi.createReservation(dto, () -> username).getStatusCode().value());
    }
}
