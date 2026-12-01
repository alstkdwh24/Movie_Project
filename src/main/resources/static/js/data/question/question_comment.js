document.addEventListener('DOMContentLoaded', (event) => {
    let Q_number = document.getElementById("gallery_name").textContent;
    $.ajax({
        type: "get",
        contentType: "application/json",
        url: `/api/inquiries/${encodeURIComponent(Q_number.trim())}/comments`,
        success: function (data) {
            console.log(data)
            // alert("성공하였숩니다.");
            create_question(data);
        },
        error: function () {
            // alert("수정을 해주세요");
        }
    });
});

// 닉네임·날짜·댓글은 사용자 입력이라 HTML로 이어 붙이지 않고 text()로 넣는다(저장형 XSS 방지)
function create_question(data) {
    const $list = $("#comment_two");
    data.forEach(function (result) {
        const $title = $('<div id="talk_contents_title_two">')
            .append($('<div class="Question_comment_title">')
                .append($('<div class="Question_id">').text("닉네임"))
                .append($('<div class="Question_id">').text(result.nickname)))
            .append($('<div class="Question_comment_title">')
                .append($('<div class="Question_id">').text("글쓴날짜"))
                .append($('<div class="Question_id">').text(result.comment_date)));
        const $contents = $('<div id="talk_contents_two">')
            .append($title)
            .append($('<div id="talk_contents_content_two">').text(result.comment))
            .append('<div id="notice_two"></div>');
        $list.append($('<div id="talk_writer_free">').append($contents));
    });
}
let comment_date_two = new Date().toISOString(); // 현재 날짜와 시간을 ISO 형식으로 설정

let nicknames = document.getElementById("name").textContent;
console.log(nicknames);
let Question_submit = document.getElementById("Question_comment_two");
console.log(Question_submit);


Question_submit.onclick = function () {
// gallery_name에서 Q_number 추출
    let Q_number = parseInt(document.getElementById("gallery_name").textContent, 10);
    console.log(Q_number);

    let QNumber=document.getElementById("QNumber").value;
    let comments = document.getElementById("textareas").value;





    $.ajax({
        type: "POST", // POST 메소드로 설정
        contentType: "application/json",
        url: `/api/inquiries/${encodeURIComponent(String(Q_number).trim())}/comments`,
        // 작성자(username·닉네임)는 서버가 로그인 사용자로 채운다
        data: JSON.stringify({
            comment: comments,
            q_number: Q_number
        }),
        success: function () {
            alert("성공하였습니다");
            let url = `/inquiries/${encodeURIComponent(String(Q_number).trim())}`;
            location.href = url; // 페이지 이동

        },
        error: function (xhr) {
            if (xhr.status === 401) {
                alert("로그인 후 댓글을 쓸 수 있습니다.");
                location.href = "/auth/login";
                return;
            }
            if (xhr.status === 403) {
                alert("본인 문의에만 댓글을 쓸 수 있습니다.");
                return;
            }
            alert("아쉽습니다.");
        }
    });

}
