// 스토어 상품 카드의 가격·"장바구니 담기". popcorn_store.js가 카드를 그린 뒤 StoreCart.attach를 부른다.
// 금액은 보여 주기만 하고 보내지 않는다(서버가 상품 테이블 가격으로 다시 계산). 서버 값은 textContent로만 넣는다
window.StoreCart = (function () {
    let notice;

    function attach(card, productType, productNumber, price) {
        if (!card || productNumber == null) {
            return;
        }
        const row = document.createElement("div");
        row.className = "store_cart_row";

        const priceText = document.createElement("strong");
        priceText.className = "store_cart_price";
        priceText.textContent = price == null ? "가격 준비 중" : Number(price).toLocaleString("ko-KR") + "원";
        row.appendChild(priceText);

        const button = document.createElement("button");
        button.type = "button";
        button.className = "store_cart_add";
        button.textContent = "장바구니 담기";
        button.disabled = price == null;
        button.addEventListener("click", function () {
            add(button, productType, productNumber);
        });
        row.appendChild(button);

        card.appendChild(row);
    }

    async function add(button, productType, productNumber) {
        button.disabled = true;
        try {
            const res = await fetch("/api/me/cart/items", {
                method: "POST",
                headers: {"Content-Type": "application/json", Accept: "application/json"},
                credentials: "same-origin",
                body: JSON.stringify({productType: productType, productNumber: productNumber, quantity: 1})
            });
            if (res.status === 401) {
                if (confirm("로그인이 필요합니다. 로그인 화면으로 갈까요?")) {
                    location.href = "/auth/login";
                }
                return;
            }
            if (!res.ok) {
                const body = await res.json().catch(function () { return null; });
                show(body && body.message ? body.message : "장바구니에 담지 못했습니다. 잠시 뒤 다시 시도해 주세요.", false);
                return;
            }
            const cart = await res.json();
            show("장바구니에 담았습니다. 지금 " + cart.totalQuantity + "개", true);
        } catch (e) {
            show("네트워크 오류로 담지 못했습니다. 연결을 확인해 주세요.", false);
        } finally {
            button.disabled = false;
        }
    }

    // 화면 아래 알림 한 개를 재사용한다(스크린리더에도 읽히게 role=status)
    function show(message, withLink) {
        if (!notice) {
            notice = document.createElement("div");
            notice.className = "store_cart_notice";
            notice.setAttribute("role", "status");
            document.body.appendChild(notice);
        }
        const text = document.createElement("span");
        text.textContent = message;
        notice.replaceChildren(text);
        if (withLink) {
            const link = document.createElement("a");
            link.href = "/my-page#cart";
            link.textContent = "장바구니 보기";
            notice.appendChild(link);
        }
        notice.classList.add("is-visible");
        clearTimeout(show.timer);
        show.timer = setTimeout(function () {
            notice.classList.remove("is-visible");
        }, 4000);
    }

    return {attach: attach};
})();
