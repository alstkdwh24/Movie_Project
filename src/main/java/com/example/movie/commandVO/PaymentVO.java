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
}
