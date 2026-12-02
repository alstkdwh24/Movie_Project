package com.example.movie.RestController;

import com.example.movie.ReservationService.CancelResult;
import com.example.movie.ReservationService.ReservationService;
import com.example.movie.commandVO.ReservationVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
public class RestReservation {

    @Autowired
    @Qualifier("reservationService")
    private ReservationService reservationService;
    @DeleteMapping("/api/me/reservations/{reservationNumber}")
    public ResponseEntity<Void> reservation_Delete(@PathVariable("reservationNumber") int reservationNumber, Principal principal){
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        ReservationVO vo = new ReservationVO();
        vo.setReservation_number(reservationNumber);
        // 본인의 결제 전 예약만 지운다. 남의 예약·결제 끝난 예약이면 0건 → 404
        vo.setUsername(principal.getName());
        int deleted = reservationService.reservation_Delete(vo);
        return deleted == 1 ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    /**
     * 결제가 끝난 본인 예약 취소(포트원 전액 환불).
     * 예약을 지우는 게 아니라 "취소"라는 처리를 만드는 요청이라 DELETE가 아닌 하위 리소스 POST로 둔다
     * (결제 전 예약 삭제 DELETE /api/me/reservations/{n}과 구분, 환불이라는 부수 효과가 있음).
     * 같은 요청을 다시 보내도 포트원 취소는 한 번만 부른다(이미 취소됐으면 200).
     */
    @PostMapping("/api/me/reservations/{reservationNumber}/cancellation")
    public ResponseEntity<Map<String, String>> cancelPaidReservation(@PathVariable("reservationNumber") int reservationNumber,
                                                                     Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        CancelResult result = reservationService.cancelPaidReservation(principal.getName(), reservationNumber);
        return switch (result) {
            case CANCELLED, ALREADY_CANCELLED -> ResponseEntity.ok(Map.of("status", "CANCELLED"));
            case NOT_FOUND -> ResponseEntity.notFound().build();  // 남의 예약도 404(있는지 알려 주지 않는다)
            case NOT_PAID, IN_PROGRESS -> ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("status", result.name()));
            case SHOW_STARTED -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("status", "SHOW_STARTED", "message", "상영 시작 후에는 취소할 수 없습니다"));
            case SHOW_TIME_UNKNOWN -> ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("status", "SHOW_TIME_UNKNOWN", "message", "상영 날짜를 확인할 수 없는 예매는 온라인으로 취소할 수 없습니다"));
            case REFUND_FAILED -> ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("status", "REFUND_FAILED"));
        };
    }
}

