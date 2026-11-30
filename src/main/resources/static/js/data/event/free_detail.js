document.addEventListener('DOMContentLoaded', (event) => {
    const talk_button_update = document.getElementById("talk_button_update_two");
    if (!talk_button_update) {
        return; // 작성자에게만 보이는 버튼
    }
    talk_button_update.onclick = function () {
        let free_number = document.getElementById("freenumber").value;
        location.href = `/community/free-posts/${encodeURIComponent(free_number)}/edit`;

    }
})
let gallery_blank_mini2 = document.querySelectorAll(".gallery_blank_mini2");
gallery_blank_mini2.forEach(function (gallery_blank_mini24) {
    gallery_blank_mini24.onclick = function () {
        document.free_detail_two.action = "/community/free-posts/" + vo.free_number;
        document.freeboard.method="Post";
        document.freeboard.submit();

    }

});
