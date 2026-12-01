const submits=document.querySelector(".bottom_submit");
submits.onclick = function (e){
    e.preventDefault();
    // 수정 화면에는 글 번호 hidden(g_number)이 있다: 새 글을 만들지 않고 그 글을 고친다
    const gNumber = document.Gallery_g_board.g_number ? document.Gallery_g_board.g_number.value : "";
    document.Gallery_g_board.action = gNumber
        ? `/community/notices/${encodeURIComponent(gNumber)}/edit`
        : "/community/notices";
    document.Gallery_g_board.method="Post"

    console.log(1);
    document.Gallery_g_board.submit();
}



