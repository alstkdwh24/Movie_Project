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

function account(data) {
    let add = '';

    data.forEach(function (result, index) {


        add += '<div class="Mypage_titles"> 회원 수정</div>' +
            '<input type="hidden" id="username">'+
            ' <div class="Mypage_input" > ' +
            '   <div class="top_left">이름</div>' +
            ' <div class="top_right"> <input type="text" class="account_text" id="namena"></div>' +
            ' </div>' +
            '<div class="blank"></div>' +
            '<div class="Mypage_input">' +
            ' <div class="top_left">닉네임</div>' +
            ' <div class="top_right"><input type="text" class="account_text" id="nickname"></div>' +
            '</div>' +
            '<div class="blank"></div>' +

            '<div class="Mypage_input">' +
            '  <div class="top_left">비밀번호</div>' +
            '<div class="top_right"><!--<input type="text" class="account_text" id="password">--></div>' +
            '</div>' +
            '<div class="blank"></div>' +

            '   <div class="Mypage_input">' +
            '<div class="top_left">핸드폰번호</div>' +
            '<div class="top_right"><input type="text" class="account_text" id="phone"></div>' +
            ' </div>' +
            ' <div class="blank"></div>' +

            '  <div class="Mypage_input">' +
            ' <div class="top_left">생년월일</div>' +
            ' <div class="top_right"><input type="date" class="account_text" id="birthDate"></div>' +
            ' </div>' +
            '  <div class="blank"></div>' +

            '  <div class="Mypage_input">' +
            '<div class="top_left">성별</div>' +
            '  <div class="top_right"><input type="text" class="account_text" id="gender"></div>' +
            '</div>' +
            '<div class="blank"></div>' +

            '  <div class="Mypage_input">' +
            '<div class="top_left">직업</div>' +
            ' <div class="top_right"><input type="text" class="account_text" id="job"></div>' +
            '</div>' +
            '<div class="blank"></div>' +

            '   <div class="Mypage_input">' +
            ' <div class="top_left">이메일</div>' +
            ' <div class="top_right"><input type="text" class="account_text" id="email"></div>' +
            '</div>'});

    const $add = $("#add").append(add);
    // 회원 정보는 사용자 입력이라 value 속성에 이어 붙이지 않고 val()로 넣는다(XSS 방지)
    const me = data[0];
    if (me) {
        ["username", "namena", "nickname", "phone", "birthDate", "gender", "job", "email"].forEach(function (key) {
            $add.find("#" + key).val(me[key] == null ? "" : me[key]);
        });
    }
}


