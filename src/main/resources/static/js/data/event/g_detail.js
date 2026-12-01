document.addEventListener("DOMContentLoaded", (event) => {
    // 버튼은 작성자(삭제는 관리자도)에게만 보인다. 남의 글이면 서버가 403
    const talk_button_cancel=document.getElementById("talk_button_cancel");
    if (talk_button_cancel) talk_button_cancel.onclick=function (e){
        e.preventDefault();
        if (!confirm("글을 삭제할까요?")) {
            return;
        }
        document.g_delete.action=`/community/notices/${encodeURIComponent(document.getElementById("g_numbers").value)}/delete`;
        document.g_delete.method="Post";
        document.g_delete.submit();

    }


    const talk_button_update=document.getElementById("talk_button_update");
    if (talk_button_update) talk_button_update.onclick=function (e){
        e.preventDefault();
        location.href=`/community/notices/${encodeURIComponent(document.getElementById("g_numbers").value)}/edit`;

    }

});