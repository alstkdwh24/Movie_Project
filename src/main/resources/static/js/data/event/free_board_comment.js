document.addEventListener('DOMContentLoaded', (event) => {
    // 댓글 불러오기 기능
    let someFreeNumber = document.getElementById("freenumber").value;
    event.preventDefault();
    $.ajax({
        type: "get",
        contentType: "application/json",
        url: `/api/free-posts/${encodeURIComponent(someFreeNumber)}/comments`,
        success: function (data) {
            create_comment(data);
        },
        error: function (err, status) {
            alert("불러오는데 실패하였습니다.")
        }
    });
    // const talk_button_update = document.getElementById("talk_button_update_two");
    // // let usernameFree=document.getElementById("usernameFree").value;
    // // let voUsername=document.getElementById("voUsername").value;
    // // if (usernameFree === voUsername) {
    // talk_button_update.onclick = function () {
    //     document.free_detail_two.action = "/free_detail_update";
    //     document.free_detail_two.submit();
    //     document.free_detail_two.method = "get"
    // }
    // }else{
    //     location.href="/community/free-posts";
    // }
    const free_number = document.getElementById("freenumber");
    // 글 삭제: 작성자 본인 또는 관리자만(서버가 확인, 남의 글이면 403). 버튼은 작성자·관리자에게만 보인다
    const talk_button_cancel = document.getElementById("talk_button_cancel_two");
    if (talk_button_cancel) {
        talk_button_cancel.onclick = function (e) {
            e.preventDefault();
            if (!confirm("글을 삭제할까요? 댓글도 함께 지워집니다.")) {
                return;
            }
            document.free_detail_two.method = "post";
            document.free_detail_two.action = `/community/free-posts/${encodeURIComponent(free_number.value)}/delete`;
            document.free_detail_two.submit();
        }
    }


let gallery_blank_mini2 = document.querySelectorAll(".mini_title_good");
// gallery_blank_mini2.forEach(function (gallery_blank_mini24) {
//     gallery_blank_mini24.onclick = function () {
//         let vo_free_number = document.getElementById("writer_number2").textContent;
//
//         document.freeboard.action = `/community/free-posts/${vo_free_number}`;
//         document.freeboard.method = "POST"; // 메서드를 POST로 설정
//         document.freeboard.submit(); // 폼 제출
//     }
})
;


// 댓글 내용·작성자·날짜는 사용자 입력이라 HTML로 이어 붙이지 않고 text()로 넣는다(저장형 XSS 방지)
function create_comment(data) {
    const $list = $("#comment_two");
    data.forEach(function (result) {
        const $idBox = $('<div id="id_two">')
            .append($('<div id="ids_two">').text("아이디"))
            .append($('<div id="username_two">').text(result.username));
        const $timeBox = $('<div id="write_time_two">')
            .append($('<div id="write_two">').text("작성시간"))
            .append($('<div id="comment_date_two">').text(result.comment_date));
        const $title = $('<div id="talk_contents_title_two">')
            .append($idBox)
            .append($('<input type="hidden" id="comment_number">').val(result.comment_number))
            .append($timeBox);
        const $content = $('<div id="talk_contents_content">')
            .text(result.comment)
            .append('<label id="label"></label>');
        $list.append(
            $('<div id="talk_writer_free">').append($('<div id="talk_comments">').append($title).append($content))
        );
    });
}

// 'beforeend'를 추가하여 HTML을 추가 댓글 쓰기 기능들

let userimage = document.getElementById("user_image");
let textarea = document.getElementById("textarea");
let write_time = document.getElementById("comment_date");
let username_user = document.getElementById("user_ids");

let hidden_free_number = document.getElementById("hidden_free_number");
let hidden_free_numbers = hidden_free_number.value;

let hi = document.getElementById("freenumber");
console.log("his", hi.value);
// console.log(hi.textContent)
let his = hi.value;
console.log("   his" + his
)
let username = username_user.value;
console.log("username:", username);
let talk_button_free = document.getElementById("talk_button_free_two");

console.log("free_number");


// 함수 호출
talk_button_free.onclick = function (event) {
    event.preventDefault(); // 기본 제출 방지

    $.ajax({
        type: "POST",
        url: `/api/free-posts/${encodeURIComponent(his)}/comments`,
        contentType: "application/json",
        data: JSON.stringify({
            // 작성자(username)는 서버가 로그인 사용자로 채운다
            comment: textarea.value, // textarea의 값을 가져옵니다.
            free_number: his
        }),
        // data:JSON.stringify(data),
        success: function (response) {
            alert("성공하였습니다");
            let url = `/community/free-posts/${encodeURIComponent(his)}`;
            location.href = url; // 페이지 이동
        },
        error: function (xhr) {
            if (xhr.status === 401) {
                alert("로그인 후 댓글을 쓸 수 있습니다.");
                location.href = "/auth/login";
                return;
            }
            alert("다시 시도하세요");
        }
    });
}


