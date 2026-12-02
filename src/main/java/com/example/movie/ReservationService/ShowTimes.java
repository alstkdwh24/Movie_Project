package com.example.movie.ReservationService;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/**
 * 예약의 movie_time 문자열에서 상영 시작 시각을 읽는다.
 * 지금 좌석 화면은 카테고리 이름(예: "10:00", 앞뒤 줄바꿈 포함)을 그대로 보내 날짜가 없을 수 있다 → 그때는 빈 값.
 */
public final class ShowTimes {

    // 상영 시간은 한국 시간으로 적혀 있다. 운영 JVM 시간대(UTC일 수 있음)와 상관없이 같은 기준으로 비교한다
    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static LocalDateTime now() {
        return LocalDateTime.now(SEOUL);
    }

    private static final List<DateTimeFormatter> FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm"));

    private ShowTimes() {
    }

    public static Optional<LocalDateTime> parse(String movieTime) {
        String value = movieTime == null ? "" : movieTime.trim();
        for (DateTimeFormatter format : FORMATS) {
            try {
                return Optional.of(LocalDateTime.parse(value, format));
            } catch (DateTimeParseException ignored) {
                // 다음 형식으로 시도
            }
        }
        return Optional.empty();
    }

    /** 상영이 시작됐거나 날짜를 읽지 못하면 true(셀프 취소 불가). 취소 API와 같은 기준이다 */
    public static boolean cancelClosed(String movieTime) {
        return parse(movieTime).map(start -> !start.isAfter(now())).orElse(true);
    }

    /** 사용자 값이라 줄바꿈을 지우고 50자로 잘라 로그 한 줄에 남긴다 */
    public static String forLog(String movieTime) {
        String value = movieTime == null ? "" : movieTime.trim().replaceAll("[\\r\\n]", " ");
        return value.substring(0, Math.min(value.length(), 50));
    }
}
