// 예약 리포트: 예약 취소와 포트원 결제.
// 결제 확정은 서버(/api/payments/confirmations)가 포트원에서 직접 조회해 상태와 금액을 검증한다.
// 포트원 API Secret은 브라우저에 두지 않는다(storeId·channelKey는 공개 식별자).
(function () {
    const config = document.getElementById("portone-config");
    if (!config) {
        return; // 이 파일을 함께 불러오는 다른 화면에서는 아무것도 하지 않는다
    }

    /** 서버에 결제 확정을 요청한다. 201·410이면 목록에서 그 예약을 지운다 */
    async function confirmPayment(paymentId, item) {
        const response = await fetch("/api/payments/confirmations", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({paymentId: paymentId})
        });
        if (response.status === 201) {
            alert("결제가 완료되었습니다.");
            item?.remove();
        } else if (response.status === 410) {
            alert("예약을 확정할 수 없어 결제를 취소(환불)했습니다. 다시 예약해 주세요.");
            item?.remove();
        } else {
            alert("결제를 확인하지 못했습니다. 결제 내역을 확인해 주세요.");
        }
    }

    // 모바일은 결제창이 페이지를 옮겨 requestPayment 뒤 코드가 돌지 않는다.
    // 포트원이 redirectUrl(이 화면)에 paymentId·code·message를 붙여 돌려보내므로 여기서 확정한다
    const returned = new URLSearchParams(window.location.search);
    const returnedPaymentId = returned.get("paymentId");
    if (returnedPaymentId) {
        history.replaceState(null, "", window.location.pathname); // 새로고침해도 다시 확정 요청하지 않게
        if (returned.get("code")) {
            alert(returned.get("message") || "결제가 완료되지 않았습니다.");
        } else {
            const returnedItem = [...document.querySelectorAll(".reservation_item")]
                .find(item => item.querySelector("#paymentId")?.textContent.trim() === returnedPaymentId);
            confirmPayment(returnedPaymentId, returnedItem);
        }
    }

    document.querySelectorAll(".reservation_item").forEach(item => {
        const reservationNumber = item.querySelector('input[name="reservation_number"]').value;
        const paymentId = item.querySelector("#paymentId").textContent.trim();

        item.querySelector(".submit").addEventListener("click", async event => {
            event.preventDefault();
            const response = await fetch(`/api/me/reservations/${encodeURIComponent(reservationNumber)}`, {
                method: "DELETE"
            });
            if (response.ok) {
                item.remove();
            } else {
                alert("예약을 취소하지 못했습니다.");
            }
        });

        item.querySelector(".submit_pay").addEventListener("click", async event => {
            event.preventDefault();
            const payment = await PortOne.requestPayment({
                storeId: config.dataset.storeId,
                channelKey: config.dataset.channelKey,
                paymentId: paymentId,
                orderName: item.querySelector("#movie_title").textContent.trim(),
                // 화면 금액으로 결제를 요청하지만, 서버가 포트원 결제 금액을 DB 예약 금액과 다시 비교한다
                totalAmount: parseInt(item.querySelector("#reservation_price").textContent, 10),
                currency: "CURRENCY_KRW",
                // KG이니시스 테스트 MID는 간편결제(EASY_PAY) 승인에서 "PG하위몰 사업자번호 오류"가 나 카드로 받는다.
                // 채널을 간편결제 전용(카카오페이 등)으로 바꾸면 EASY_PAY여야 한다(아니면 결제창 호출이 400)
                payMethod: "CARD",
                redirectUrl: window.location.origin + window.location.pathname
            });
            if (payment == null) {
                return; // 페이지가 redirectUrl로 옮겨 가는 중
            }
            if (payment.code != null) {
                alert(payment.message);
                return;
            }
            await confirmPayment(paymentId, item);
        });
    });
})();
