// 마이페이지 탭(회원 수정 / 결제 내역 / 장바구니)과 결제 내역 조회. 장바구니 목록은 Mypage_cart.js가 그린다. 조회만 하고 취소·환불은 여기서 하지 않는다.
// 서버 값은 모두 textContent로 넣는다(HTML 문자열에 이어 붙이지 않는다: 저장형 XSS 방지)
document.addEventListener("DOMContentLoaded", function () {
    const tabs = Array.from(document.querySelectorAll('.Mypage_tabs [role="tab"]'));
    if (tabs.length === 0) {
        return;
    }
    let paymentsLoaded = false;

    function selectTab(tab, focus) {
        tabs.forEach(function (t) {
            const selected = t === tab;
            t.setAttribute("aria-selected", String(selected));
            t.tabIndex = selected ? 0 : -1;
            document.getElementById(t.getAttribute("aria-controls")).hidden = !selected;
        });
        if (focus) {
            tab.focus();
        }
        // 새로고침·링크로 같은 탭을 다시 열 수 있게 주소 해시만 바꾼다(기록은 쌓지 않는다)
        history.replaceState(null, "", tab.dataset.hash ? "#" + tab.dataset.hash : location.pathname + location.search);
        // 다른 탭 스크립트(Mypage_cart.js)가 자기 탭이 열릴 때 목록을 불러온다
        document.dispatchEvent(new CustomEvent("mypage:tabshown", {detail: {id: tab.id}}));
        if (tab.id === "tab_payments" && !paymentsLoaded) {
            paymentsLoaded = true;
            loadPayments();
        }
    }

    tabs.forEach(function (tab, index) {
        tab.addEventListener("click", function () {
            selectTab(tab, false);
        });
        tab.addEventListener("keydown", function (e) {
            if (e.key !== "ArrowRight" && e.key !== "ArrowLeft") {
                return;
            }
            e.preventDefault();
            const next = (index + (e.key === "ArrowRight" ? 1 : tabs.length - 1)) % tabs.length;
            selectTab(tabs[next], true);
        });
    });

    const hashTab = tabs.find(function (t) {
        return t.dataset.hash && "#" + t.dataset.hash === location.hash;
    });
    if (hashTab) {
        selectTab(hashTab, false);
    }

    function loadPayments() {
        const status = document.getElementById("pay_status");
        const list = document.getElementById("pay_list");
        list.replaceChildren();
        showStatus(status, "결제 내역을 불러오는 중입니다.");

        fetch("/api/me/payments", {headers: {Accept: "application/json"}, credentials: "same-origin"})
            .then(function (res) {
                // 로그인이 풀리면 401(또는 로그인 화면으로 돌려보냄)이 온다
                if (res.status === 401 || res.redirected) {
                    const error = new Error("unauthorized");
                    error.unauthorized = true;
                    throw error;
                }
                if (!res.ok) {
                    throw new Error("HTTP " + res.status);
                }
                return res.json();
            })
            .then(function (payments) {
                renderPayments(Array.isArray(payments) ? payments : [], status, list);
            })
            .catch(function (error) {
                if (error.unauthorized) {
                    showStatus(status, "로그인이 필요합니다. 다시 로그인한 뒤 확인해 주세요.", {href: "/auth/login", text: "로그인하기"});
                    return;
                }
                showStatus(status, "결제 내역을 불러오지 못했습니다. 잠시 뒤 다시 시도해 주세요.", {
                    text: "다시 시도", onClick: loadPayments
                });
            });
    }

    function renderPayments(payments, status, list) {
        const summary = document.getElementById("pay_summary");
        if (payments.length === 0) {
            summary.textContent = "결제한 예매를 최근 순으로 보여 줍니다.";
            showStatus(status, "아직 결제 내역이 없습니다.", {href: "/reservations/new", text: "영화 예매하러 가기"});
            return;
        }
        summary.textContent = "총 " + payments.length + "건 · 최근 결제 순";
        status.replaceChildren();
        status.className = "pay_status";
        payments.forEach(function (p) {
            list.appendChild(paymentItem(p));
        });
    }

    function paymentItem(p) {
        const li = el("li", "pay_item");

        const main = el("div", "pay_main");
        main.appendChild(el("h3", "pay_title", p.movie_title || "영화 정보 없음"));
        const meta = el("dl", "pay_meta");
        addMeta(meta, "상영 일시", p.movie_time);
        addMeta(meta, "상영관", p.movie_place);
        addMeta(meta, "좌석", p.movie_Seat);
        addMeta(meta, "결제번호", p.paymentId);
        main.appendChild(meta);
        li.appendChild(main);

        const side = el("div", "pay_side");
        const state = paymentState(p);
        side.appendChild(el("span", "pay_badge pay_badge--" + state.tone, state.label));
        side.appendChild(el("strong", "pay_price", formatPrice(p.reservation_price)));
        side.appendChild(el("span", "pay_date", "결제일 " + formatDateTime(p.payment_time)));
        if (p.cancelled_at) {
            side.appendChild(el("span", "pay_date", "취소일 " + formatDateTime(p.cancelled_at)));
        }
        li.appendChild(side);
        return li;
    }

    // 결제(movie_payment.status)가 취소면 취소로, 아니면 예약 쪽 진행 상태(취소 중·환불 실패)를 먼저 보여 준다
    function paymentState(p) {
        if (p.status === "CANCELLED") {
            return {label: "결제 취소", tone: "muted"};
        }
        if (p.reservation_status === "CANCELLING") {
            return {label: "취소 처리 중", tone: "warn"};
        }
        if (p.reservation_status === "REFUND_FAILED") {
            return {label: "환불 실패 · 문의 필요", tone: "danger"};
        }
        if (p.status === "PAID" || !p.status) {
            return {label: "결제 완료", tone: "paid"};
        }
        return {label: p.status, tone: "muted"};
    }

    function addMeta(dl, label, value) {
        if (value == null || value === "") {
            return;
        }
        const row = el("div", "pay_meta_row");
        row.appendChild(el("dt", null, label));
        row.appendChild(el("dd", null, String(value)));
        dl.appendChild(row);
    }

    function formatPrice(price) {
        if (price == null || price === "") {
            return "-";
        }
        const text = String(price).trim();
        return /^\d+$/.test(text) ? Number(text).toLocaleString("ko-KR") + "원" : text;
    }

    // "2026-12-04 15:38:00"(또는 T 구분) → "2026.12.04 15:38". 다른 형식은 받은 그대로 보여 준다
    function formatDateTime(value) {
        if (!value) {
            return "-";
        }
        const m = /^(\d{4})-(\d{2})-(\d{2})[ T](\d{2}):(\d{2})/.exec(String(value));
        return m ? m[1] + "." + m[2] + "." + m[3] + " " + m[4] + ":" + m[5] : String(value);
    }

    function showStatus(status, message, action) {
        status.replaceChildren(el("p", "pay_status_text", message));
        status.className = "pay_status pay_status--box";
        if (!action) {
            return;
        }
        let control;
        if (action.href) {
            control = el("a", "pay_status_action", action.text);
            control.href = action.href;
        } else {
            control = el("button", "pay_status_action", action.text);
            control.type = "button";
            control.addEventListener("click", action.onClick);
        }
        status.appendChild(control);
    }

    function el(tag, className, text) {
        const node = document.createElement(tag);
        if (className) {
            node.className = className;
        }
        if (text != null) {
            node.textContent = text;
        }
        return node;
    }
});
