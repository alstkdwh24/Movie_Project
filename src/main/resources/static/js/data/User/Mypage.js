document.addEventListener("DOMContentLoaded", (event) => {
    // 서버가 로그인한 사용자 기준으로 돌려준다(username을 보내지 않는다)
    $.ajax({
        type: "GET",
        contentType: "application/json",
        url: "/api/me",
        success: function (data) {
            account([data])

        }
        ,
        error: function () {
            alert("잘못되었습니다.")
        }

    });
});

// 라벨과 입력칸을 for로 묶은 한 줄. control은 고정 마크업만 넘긴다(사용자 값은 아래에서 val()로 넣는다)
function accountRow(id, label, control) {
    return '<div class="Mypage_input">' +
        '<label class="top_left" for="' + id + '">' + label + '</label>' +
        '<div class="top_right">' + control + '</div>' +
        '</div>';
}

function account(data) {
    let add = '';

    data.forEach(function () {
        // 비밀번호는 이 API(/api/me PUT)로 바꾸지 않아서 입력칸 없는 줄을 두지 않는다
        add += '<h2 class="Mypage_titles">회원 수정</h2>' +
            '<p class="Mypage_desc">비어 있는 항목은 입력한 뒤 수정을 누르면 저장됩니다.</p>' +
            '<input type="hidden" id="username">' +
            '<div class="Mypage_fields">' +
            accountRow("namena", "이름",
                '<input type="text" class="account_text" id="namena" autocomplete="name" placeholder="홍길동">') +
            accountRow("nickname", "닉네임",
                '<input type="text" class="account_text" id="nickname" autocomplete="nickname">') +
            // 서버가 phone을 숫자(Integer)로 받으므로 하이픈 없이 숫자만 안내한다
            accountRow("phone", "핸드폰번호",
                '<input type="tel" class="account_text" id="phone" inputmode="numeric" autocomplete="tel" placeholder="숫자만 입력 (예: 01012345678)">') +
            accountRow("birthDate", "생년월일",
                '<input type="date" class="account_text" id="birthDate" autocomplete="bday">') +
            // 가입 폼(join.html)과 같은 값(man/woman)을 보낸다
            accountRow("gender", "성별",
                '<select class="account_text" id="gender" autocomplete="sex">' +
                '<option value="">선택 안 함</option>' +
                '<option value="man">남</option>' +
                '<option value="woman">여</option>' +
                '</select>') +
            accountRow("job", "직업",
                '<input type="text" class="account_text" id="job" autocomplete="organization-title" placeholder="예: 회사원">') +
            accountRow("email", "이메일",
                '<input type="email" class="account_text" id="email" autocomplete="email" placeholder="example@email.com">') +
            '</div>';
    });

    const $add = $("#add").append(add);
    // 회원 정보는 사용자 입력이라 value 속성에 이어 붙이지 않고 val()로 넣는다(XSS 방지)
    const me = data[0];
    if (me) {
        const $gender = $add.find("#gender");
        // 예전에 자유 입력으로 저장된 성별 값도 그대로 보이고, 손대지 않으면 그대로 다시 저장되게 한다
        if (me.gender && $gender.find("option").filter(function () { return this.value === me.gender; }).length === 0) {
            $gender.append($("<option>").val(me.gender).text(me.gender));
        }
        ["username", "namena", "nickname", "phone", "birthDate", "gender", "job", "email"].forEach(function (key) {
            $add.find("#" + key).val(me[key] == null ? "" : me[key]);
        });
    }
}
