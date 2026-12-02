package com.example.movie.ReservationService;

/** 결제 후 예약 취소 결과. 컨트롤러가 HTTP 상태로 바꾼다. */
public enum CancelResult {
    CANCELLED,          // 포트원 취소 성공, 예약·결제 CANCELLED
    ALREADY_CANCELLED,  // 이미 취소된 예약(같은 요청을 다시 보냄)
    NOT_FOUND,          // 본인 예약이 없음(남의 예약 포함)
    NOT_PAID,           // 결제 전(PENDING·EXPIRING) 예약. 결제 전 취소는 DELETE를 쓴다
    IN_PROGRESS,        // 다른 요청이 취소 중
    SHOW_STARTED,       // 상영 시작 후라 취소할 수 없음
    SHOW_TIME_UNKNOWN,  // movie_time에 날짜가 없어 상영 전인지 알 수 없음 → 취소하지 않는다
    REFUND_FAILED       // 포트원 취소 실패. 다시 요청할 수 있다
}
