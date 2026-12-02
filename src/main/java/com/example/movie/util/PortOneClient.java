package com.example.movie.util;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * 포트원 V2 결제 단건 조회와 결제 취소.
 * API Secret은 서버 설정(portone.api-secret)에서만 읽는다. 브라우저로 보내지 않는다.
 */
@Component
public class PortOneClient {

    private static final String PAYMENT_URL = "https://api.portone.io/payments/{paymentId}";
    private static final String CANCEL_URL = "https://api.portone.io/payments/{paymentId}/cancel";

    private final RestTemplate restTemplate;
    private final String apiSecret;
    private final String storeId;

    public PortOneClient(RestTemplate restTemplate, @Value("${portone.api-secret:}") String apiSecret,
                         @Value("${portone.store-id:}") String storeId) {
        this.restTemplate = restTemplate;
        this.apiSecret = apiSecret;
        this.storeId = storeId;
    }

    /** 결제가 없으면 null. 그 밖의 통신 오류는 RestClientException으로 올린다. */
    public PortOnePayment getPayment(String paymentId) {
        checkPaymentId(paymentId);
        HttpHeaders headers = authHeaders();
        try {
            // storeId를 주면 포트원이 우리 상점 결제만 돌려준다(다른 상점 결제는 404 → null)
            JsonNode body = storeId.isBlank()
                    ? restTemplate.exchange(PAYMENT_URL, HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class, paymentId).getBody()
                    : restTemplate.exchange(PAYMENT_URL + "?storeId={storeId}", HttpMethod.GET, new HttpEntity<>(headers),
                            JsonNode.class, paymentId, storeId).getBody();
            if (body == null) {
                throw new IllegalStateException("포트원 결제 조회 응답이 비어 있습니다");
            }
            return new PortOnePayment(body.path("status").asText(), body.path("amount").path("total").asLong(-1),
                    body.path("currency").asText());
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    /** 결제 전액 취소(amount를 보내지 않으면 전액, reason은 필수). 실패하면 RestClientException을 올린다. */
    public void cancelPayment(String paymentId, String reason) {
        checkPaymentId(paymentId);
        HttpHeaders headers = authHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, String> body = new HashMap<>();
        body.put("reason", reason);
        if (!storeId.isBlank()) {
            body.put("storeId", storeId);
        }
        restTemplate.exchange(CANCEL_URL, HttpMethod.POST, new HttpEntity<>(body, headers), JsonNode.class, paymentId);
    }

    /** 경로 변수로 들어가는 값이라 / . 같은 문자가 섞이면 다른 결제 경로로 바뀔 수 있다 */
    private static void checkPaymentId(String paymentId) {
        if (paymentId == null || !paymentId.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("paymentId 형식이 올바르지 않습니다");
        }
    }

    private HttpHeaders authHeaders() {
        if (apiSecret.isBlank()) {
            throw new IllegalStateException("portone.api-secret 설정이 없습니다");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, "PortOne " + apiSecret);
        return headers;
    }

    /** currency는 포트원 Currency 값("KRW" 등) */
    public record PortOnePayment(String status, long totalAmount, String currency) {
        public boolean isPaid() {
            return "PAID".equals(status);
        }

        /** 원화로 정확히 그 금액이 결제됐는지. 통화는 브라우저가 정하므로 금액 숫자만 비교하면 안 된다 */
        public boolean paidKrw(long expectedAmount) {
            return "KRW".equals(currency) && totalAmount == expectedAmount;
        }

        /** 완전 취소. 부분 취소(PARTIAL_CANCELLED)는 아니다 */
        public boolean isCancelled() {
            return "CANCELLED".equals(status);
        }
    }
}
