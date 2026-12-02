package com.example.movie;

import com.example.movie.util.PortOneClient;
import com.example.movie.util.PortOneClient.PortOnePayment;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** 포트원 V2 결제 단건 조회 요청 형식(주소·인증 헤더)과 응답 해석을 확인한다. 실제 포트원에는 요청하지 않는다. */
class PortOneClientTest {

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    @Test
    void 결제_상태와_총액을_읽는다() {
        server.expect(requestTo("https://api.portone.io/payments/pay-1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "PortOne test-secret"))
                .andRespond(withSuccess("{\"status\":\"PAID\",\"amount\":{\"total\":1000,\"paid\":1000},\"currency\":\"KRW\"}",
                        MediaType.APPLICATION_JSON));

        PortOnePayment payment = new PortOneClient(restTemplate, "test-secret", "").getPayment("pay-1");

        assertThat(payment.isPaid()).isTrue();
        assertThat(payment.totalAmount()).isEqualTo(1000);
        assertThat(payment.paidKrw(1000)).isTrue();
        server.verify();
    }

    @Test
    void 원화가_아니거나_통화가_없으면_금액이_같아도_paidKrw가_아니다() {
        assertThat(new PortOnePayment("PAID", 1000, "USD").paidKrw(1000)).isFalse();
        assertThat(new PortOnePayment("PAID", 1000, "").paidKrw(1000)).isFalse();
        assertThat(new PortOnePayment("PAID", 999, "KRW").paidKrw(1000)).isFalse();
    }

    @Test
    void 상점_아이디가_있으면_조회에는_쿼리로_취소에는_본문으로_보낸다() {
        server.expect(requestTo("https://api.portone.io/payments/pay-1?storeId=store-1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"status\":\"PAID\",\"amount\":{\"total\":1000},\"currency\":\"KRW\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.portone.io/payments/pay-1/cancel"))
                .andExpect(content().json("{\"reason\":\"고객 요청 취소\",\"storeId\":\"store-1\"}", true))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        PortOneClient client = new PortOneClient(restTemplate, "test-secret", "store-1");
        assertThat(client.getPayment("pay-1").paidKrw(1000)).isTrue();
        client.cancelPayment("pay-1", "고객 요청 취소");

        server.verify();
    }

    @Test
    void 결제가_없으면_null() {
        server.expect(requestTo("https://api.portone.io/payments/none")).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(new PortOneClient(restTemplate, "test-secret", "").getPayment("none")).isNull();
    }

    @Test
    void 결제_취소는_cancel_경로에_취소_사유만_보내_전액_취소한다() {
        server.expect(requestTo("https://api.portone.io/payments/pay-1/cancel"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "PortOne test-secret"))
                .andExpect(content().json("{\"reason\":\"예약 시간이 지나 좌석이 해제됨\"}", true))
                .andRespond(withSuccess("{\"cancellation\":{\"status\":\"SUCCEEDED\"}}", MediaType.APPLICATION_JSON));

        new PortOneClient(restTemplate, "test-secret", "").cancelPayment("pay-1", "예약 시간이 지나 좌석이 해제됨");

        server.verify();
    }

    @Test
    void Secret_설정이_없으면_요청하지_않고_예외() {
        assertThatThrownBy(() -> new PortOneClient(restTemplate, "", "").getPayment("pay-1"))
                .isInstanceOf(IllegalStateException.class);
        server.verify(); // 요청이 하나도 없어야 한다
    }
}
