package com.example.movie.commandVO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PaymentVO {
    private String paymentId;
    private String movie_title;
    private String movie_place;
    private String movie_time;
    private String movie_Seat;
    private String reservation_price;
    private String payment_time;
    private String username;
    private String UserPhone;
//    private String Token;
//    private String imp_uid;
    private String accessToken;
    private List<PaymentResponseVO> payments;
    private String payment_time_two;
    private String status;             // 결제 상태: PAID·CANCELLED
    private String cancelled_at;
    private Integer reservation_number; // 결제 후 취소 API에 쓴다
    private String reservation_status;  // 예약 상태: 취소 중(CANCELLING)·환불 실패(REFUND_FAILED) 표시용
    private String status_changed_at;   // 예약 상태가 바뀐 시각
    private Boolean cancel_stale;       // CANCELLING이 5분 넘게 멈춤 → 다시 취소할 수 있다(서버 시각 기준)
    private Boolean show_started;       // 상영 시작 후라 취소 버튼을 숨긴다(movie_time에 날짜가 있을 때만)
}
