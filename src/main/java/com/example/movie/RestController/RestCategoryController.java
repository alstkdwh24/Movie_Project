package com.example.movie.RestController;

import com.example.movie.ReservationService.ReservationService;
import com.example.movie.commandVO.CategoryVO;
import com.example.movie.commandVO.ReservationVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@RestController
public class RestCategoryController {

    @Autowired
    @Qualifier("reservationService")
    private ReservationService reservationService;

    // 좌석 가격은 서버가 정한다(화면의 hidden 값은 바꿀 수 있으므로 믿지 않는다)
    @Value("${reservation.seat-price:1000}")
    private int seatPrice;

    // 한 사용자가 결제하지 않고 잡아 둘 수 있는 좌석 수. 만료(기본 10분) 전에 좌석을 몽땅 잡아 두는 것을 막는다
    @Value("${reservation.max-pending-seats:6}")
    private int maxPendingSeats = 6;

    // 좌석 화면(reservation_chair.html)의 값은 "A-1" ~ "E-10". 대소문자·공백·하이픈 없는 "a1"·앞자리 0("A-01")도 같은 좌석으로 본다
    private static final Pattern SEAT = Pattern.compile("([A-Z])-?0*([1-9][0-9]?)");

    // 상영 시간에 날짜가 들어 있으면 지난 상영인지 확인한다. 지금 화면은 카테고리 이름(예: "10:00")을 그대로 보내
    // 날짜가 없을 수 있어, 읽지 못하면 거부하지 않고 로그만 남긴다
    private static final List<DateTimeFormatter> SHOWTIME_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm"));


    @GetMapping(value = "/api/movie-categories", params = "level=1")
    public ResponseEntity<ArrayList<CategoryVO>> getMovieCategory(){
        return new ResponseEntity<>(reservationService.getMovieCategory(), HttpStatus.OK);
    }
    @GetMapping(value = "/api/movie-categories", params = "level=2")
    public ResponseEntity<ArrayList<CategoryVO>> getMovieCategory2(){
        return new ResponseEntity<>(reservationService.getMovieCategory2(), HttpStatus.OK);
    }
    @GetMapping(value = "/api/movie-categories", params = "level=3")
    public ResponseEntity<ArrayList<CategoryVO>> getMovieCategory3(){
        return new ResponseEntity<>(reservationService.getMovieCategory3(), HttpStatus.OK);
    }
    @GetMapping("/api/movie-categories/{groupId}/children")
    public ResponseEntity<ArrayList<CategoryVO>> getMovieCategoryChild(@PathVariable("groupId") String group_id,
                                                                        @RequestParam("parentLevel") Integer movie_category_lv,
                                                                       @RequestParam("detailParentLevel") Integer movie_detail_lv){
        CategoryVO vo=CategoryVO.builder().group_id(group_id)
                .movie_category_lv(movie_category_lv)
                .movie_detail_lv(movie_detail_lv)
                .build();
        return new ResponseEntity<>(reservationService.getMovieCategoryChild(vo), HttpStatus.OK);
    }
    @PostMapping("/api/reservations")
    public ResponseEntity<ReservationVO> createReservation(@RequestBody  ReservationVO vo, Principal principal) {
        if (principal == null) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        // 좌석 값을 한 형식으로 맞춰 저장한다. 형식이 다르면 같은 좌석이 유니크 제약을 비껴 두 번 팔린다
        String seat = normalizeSeat(vo.getMovieSeat());
        if (seat == null) {
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        }
        vo.setMovieSeat(seat);
        // movie_time은 저장 값을 바꾸지 않는다(기존 예약과 같은 문자열이어야 좌석 유니크 제약이 맞물린다)
        if (isPastShowtime(vo.getMovieTime())) {
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        }
        if (reservationService.countPendingSeats(principal.getName()) >= maxPendingSeats) {
            // 동시에 여러 요청이 오면 상한을 한두 장 넘길 수 있다(엄격한 한도가 아니라 몰아 잡기 방지용)
            return new ResponseEntity<>(HttpStatus.CONFLICT);
        }
        vo.setUsername(principal.getName());
        vo.setReservation_price(String.valueOf(seatPrice));
        // paymentId도 서버가 만든다. 클라이언트 값을 받으면 이미 결제된 paymentId를 다른 좌석에 다시 쓸 수 있다
        vo.setPaymentId(ReservationService.PAYMENT_ID_PREFIX + UUID.randomUUID());
        try {
            int saveReservation = reservationService.movie_report_resist(vo);
            if (saveReservation == 1) {
                return new ResponseEntity<>(vo, HttpStatus.CREATED);
            }
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        } catch (DuplicateKeyException e) {
            // 좌석 유니크 제약(uq_reservation_seat) 위반 = 이미 예매된 좌석
            return new ResponseEntity<>(HttpStatus.CONFLICT);
        }
    }

    /** "A-1" 형식으로 맞춘다. 좌석 형식이 아니면 null */
    static String normalizeSeat(String raw) {
        if (raw == null) {
            return null;
        }
        Matcher m = SEAT.matcher(raw.replaceAll("\\s", "").toUpperCase(Locale.ROOT));
        return m.matches() ? m.group(1) + "-" + m.group(2) : null;
    }

    private static boolean isPastShowtime(String movieTime) {
        String value = movieTime == null ? "" : movieTime.trim();
        for (DateTimeFormatter format : SHOWTIME_FORMATS) {
            try {
                return LocalDateTime.parse(value, format).isBefore(LocalDateTime.now());
            } catch (DateTimeParseException ignored) {
                // 다음 형식으로 시도
            }
        }
        // 줄바꿈을 지워 로그 한 줄에 남긴다(사용자 값이라 로그 줄을 꾸며 넣지 못하게)
        log.info("상영 시간에 날짜가 없어 지난 상영인지 확인하지 못함 movieTime='{}'",
                value.replaceAll("[\\r\\n]", " ").substring(0, Math.min(value.length(), 50)));
        return false;
    }
}
