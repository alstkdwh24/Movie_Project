// 결제 내역: 로그인한 본인 것만(/api/me/payments). 서버 값은 HTML 문자열에 이어 붙이지 않고 textContent로 넣는다
document.addEventListener('DOMContentLoaded', loadPaymentReport);

const STATUS_TEXT = {
    PAID: "결제 완료",
    CANCELLING: "취소 중",
    REFUND_FAILED: "환불 실패",
    CANCELLED: "취소됨"
};

async function loadPaymentReport() {
    const response = await fetch("/api/me/payments", {credentials: "same-origin"});
    if (!response.ok) {
        return;
    }
    const list = document.getElementById("product_list");
    list.querySelectorAll(".product_list_top").forEach(row => row.remove());
    (await response.json()).forEach(payment => list.appendChild(paymentRow(payment)));
}

// 예약 상태(취소 중·환불 실패)가 결제 상태보다 자세하다. 예약 행이 없으면 결제 상태를 쓴다
function statusOf(payment) {
    if (payment.reservation_status === "CANCELLING" || payment.reservation_status === "REFUND_FAILED") {
        return payment.reservation_status;
    }
    return payment.status === "CANCELLED" || payment.reservation_status === "CANCELLED" ? "CANCELLED" : "PAID";
}

function cell(className, text) {
    const div = document.createElement("div");
    div.className = className;
    div.textContent = text == null ? "" : text;
    return div;
}

function paymentRow(payment) {
    const row = document.createElement("div");
    row.className = "product_list_top";
    row.appendChild(cell("payment_id_cell", payment.paymentId));
    row.appendChild(cell("list_bottom", payment.movie_title));
    row.appendChild(cell("list_bottom", payment.movie_time));
    row.appendChild(cell("list_bottom", payment.movie_place));
    row.appendChild(cell("list_bottom", payment.movie_Seat));
    row.appendChild(cell("list_bottom", payment.reservation_price));
    row.appendChild(cell("list_bottom", payment.payment_time ? String(payment.payment_time).substring(11, 19) : ""));

    const status = statusOf(payment);
    const statusCell = cell("list_bottom", STATUS_TEXT[status]);
    // 결제 완료(상영 전)는 취소, 환불 실패·5분 넘게 멈춘 취소 중은 다시 취소할 수 있다(판단은 서버 값)
    const canCancel = (status === "PAID" && !payment.show_started)
        || status === "REFUND_FAILED"
        || (status === "CANCELLING" && payment.cancel_stale);
    if (canCancel && payment.reservation_number != null) {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "payment_cancel_button";
        button.textContent = status === "PAID" ? "취소" : "다시 취소";
        button.addEventListener("click", () => cancelReservation(payment.reservation_number, button));
        statusCell.appendChild(button);
    }
    row.appendChild(statusCell);
    return row;
}

async function cancelReservation(reservationNumber, button) {
    if (!confirm("예매를 취소하고 결제를 환불할까요?")) {
        return;
    }
    button.disabled = true; // 두 번 눌러도 서버가 한 번만 처리하지만, 요청 자체를 줄인다
    const response = await fetch(`/api/me/reservations/${encodeURIComponent(reservationNumber)}/cancellation`, {
        method: "POST",
        credentials: "same-origin"
    });
    if (response.ok) {
        alert("취소되었습니다. 환불은 카드사에 따라 며칠 걸릴 수 있습니다.");
    } else if (response.status === 409) {
        const body = await response.json().catch(() => ({}));
        alert(body.status === "SHOW_STARTED" ? body.message : "이미 취소 중이거나 취소할 수 없는 예약입니다.");
    } else if (response.status === 502) {
        alert("환불 요청이 실패했습니다. 잠시 후 다시 시도해 주세요.");
    } else {
        alert("취소하지 못했습니다. 다시 시도해 주세요.");
    }
    await loadPaymentReport();
}
