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

function create_question(data) {
    let Question = '';
    data.forEach(function (result) {
        Question += '<div id="talk_writer_free">' +

            // '  <div id="talk_img_two">' +
            // ' <input type="image" alt="" id="input_img_two">' +
            // '</div>' +
            ' <div id="talk_contents_two">' +
            ' <div id="talk_contents_title_two"> ' +
            ' <div class="Question_comment_title">' +
            '                                <div class="Question_id">닉네임</div>' +
            '                                <div class="Question_id" data-Question=\'' + JSON.stringify(result) + '\'>' + result.nickname + '</div>' +
            '                            </div>' +
            '                            <div class="Question_comment_title">' +
            '                                <div class="Question_id">글쓴날짜</div>' +
            '                                <div class="Question_id">' + result.comment_date + '</div>' +
            '                            </div></div>' +
            ' <div id="talk_contents_content_two">' + result.comment + '</div>' +
            ' <div id="notice_two"></div>' +
            ' </div>' +
            '</div>'
    });
    $("#comment_two").append(Question);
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
