// 마이페이지 장바구니 탭: 목록·수량 변경·빼기. 결제는 아직 없다.
// 금액은 서버(/api/me/cart)가 상품 가격으로 계산한 값만 보여 준다. 서버 값은 모두 textContent로 넣는다
(function () {
    const MAX_QUANTITY = 99;
    const TYPE_LABEL = {SNACK: "간식·콤보", GIFT: "기프트카드", TICKET: "관람권"};

    // 탭 전환은 Mypage_payments.js가 하고, 장바구니 탭이 열릴 때마다 최신 목록을 다시 받는다
    document.addEventListener("mypage:tabshown", function (e) {
        if (e.detail && e.detail.id === "tab_cart") {
            loadCart();
        }
    });

    function loadCart() {
        const status = document.getElementById("cart_status");
        document.getElementById("cart_list").replaceChildren();
        document.getElementById("cart_total").hidden = true;
        showStatus(status, "장바구니를 불러오는 중입니다.");
        request("GET", "/api/me/cart")
            .then(render)
            .catch(function (error) {
                handleError(error, "장바구니를 불러오지 못했습니다. 잠시 뒤 다시 시도해 주세요.", true);
            });
    }

    // fetch 공통: 401·오류 응답을 예외로 바꾸고, 본문이 있으면 JSON으로 돌려준다
    async function request(method, url, body) {
        const options = {method: method, headers: {Accept: "application/json"}, credentials: "same-origin"};
        if (body !== undefined) {
            options.headers["Content-Type"] = "application/json";
            options.body = JSON.stringify(body);
        }
        const res = await fetch(url, options);
        if (res.status === 401 || res.redirected) {
            const error = new Error("unauthorized");
            error.unauthorized = true;
            throw error;
        }
        if (!res.ok) {
            const data = await res.json().catch(function () { return null; });
            const error = new Error("HTTP " + res.status);
            error.serverMessage = data && data.message ? data.message : null;
            error.status = res.status;
            throw error;
        }
        return res.status === 204 ? null : res.json();
    }

    function render(cart) {
        const status = document.getElementById("cart_status");
        const list = document.getElementById("cart_list");
        const summary = document.getElementById("cart_summary");
        const total = document.getElementById("cart_total");
        list.replaceChildren();
        const items = cart && Array.isArray(cart.items) ? cart.items : [];
        if (items.length === 0) {
            summary.textContent = "스토어에서 담은 상품입니다.";
            total.hidden = true;
            showStatus(status, "장바구니가 비어 있습니다.", {href: "/store", text: "스토어 둘러보기"});
            return;
        }
        summary.textContent = "총 " + items.length + "종 · 상품 " + cart.totalQuantity + "개";
        status.replaceChildren();
        status.className = "pay_status";
        items.forEach(function (item) {
            list.appendChild(cartItem(item));
        });
        document.getElementById("cart_total_price").textContent = formatPrice(cart.totalPrice);
        total.hidden = false;
    }

    function cartItem(item) {
        const li = el("li", "pay_item cart_item" + (item.available ? "" : " cart_item--off"));

        const main = el("div", "pay_main");
        main.appendChild(el("span", "cart_type", TYPE_LABEL[item.productType] || item.productType));
        main.appendChild(el("h3", "pay_title", item.name || "판매가 끝난 상품"));
        main.appendChild(el("p", "cart_unit", item.available
            ? "개당 " + formatPrice(item.unitPrice)
            : "판매가 끝났거나 가격이 없는 상품이라 합계에서 뺐습니다."));
        li.appendChild(main);

        const side = el("div", "pay_side");
        side.appendChild(quantityControl(item));
        side.appendChild(el("strong", "pay_price", item.available ? formatPrice(item.lineTotal) : "-"));
        const remove = el("button", "cart_remove", "빼기");
        remove.type = "button";
        remove.setAttribute("aria-label", (item.name || "상품") + " 빼기");
        remove.addEventListener("click", function () {
            mutate(remove, "DELETE", "/api/me/cart/items/" + encodeURIComponent(item.cartNumber));
        });
        side.appendChild(remove);
        li.appendChild(side);
        return li;
    }

    function quantityControl(item) {
        const box = el("div", "cart_qty");
        box.setAttribute("role", "group");
        box.setAttribute("aria-label", (item.name || "상품") + " 수량");
        const minus = el("button", "cart_qty_btn", "−");
        minus.type = "button";
        minus.setAttribute("aria-label", "수량 줄이기");
        minus.disabled = item.quantity <= 1;
        const value = el("span", "cart_qty_value", String(item.quantity));
        const plus = el("button", "cart_qty_btn", "+");
        plus.type = "button";
        plus.setAttribute("aria-label", "수량 늘리기");
        plus.disabled = item.quantity >= MAX_QUANTITY;
        const url = "/api/me/cart/items/" + encodeURIComponent(item.cartNumber);
        minus.addEventListener("click", function () {
            mutate(minus, "PATCH", url, {quantity: item.quantity - 1});
        });
        plus.addEventListener("click", function () {
            mutate(plus, "PATCH", url, {quantity: item.quantity + 1});
        });
        box.append(minus, value, plus);
        return box;
    }

    // 바꾼 뒤에는 서버가 다시 계산한 장바구니로 화면을 새로 그린다
    function mutate(button, method, url, body) {
        button.disabled = true;
        request(method, url, body)
            .then(function (cart) {
                if (cart) {
                    render(cart);
                } else {
                    loadCart();
                }
            })
            .catch(function (error) {
                button.disabled = false;
                if (error.status === 404) {
                    loadCart(); // 다른 창에서 이미 빼는 등 줄이 없어졌다
                    return;
                }
                handleError(error, error.serverMessage || "변경하지 못했습니다. 잠시 뒤 다시 시도해 주세요.", false);
            });
    }

    function handleError(error, message, retry) {
        const status = document.getElementById("cart_status");
        if (error.unauthorized) {
            showStatus(status, "로그인이 필요합니다. 다시 로그인한 뒤 확인해 주세요.", {href: "/auth/login", text: "로그인하기"});
            return;
        }
        if (!retry) {
            alert(message);
            return;
        }
        showStatus(status, message, {text: "다시 시도", onClick: loadCart});
    }

    function formatPrice(price) {
        return price == null ? "-" : Number(price).toLocaleString("ko-KR") + "원";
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
})();
