document.addEventListener("DOMContentLoaded", (event) => {
    const talk_button_cancel=document.getElementById("talk_button_cancel");
    talk_button_cancel.onclick=function (){
        document.g_delete.action=`/community/notices/${encodeURIComponent(document.getElementById("g_numbers").value)}/delete`;
        document.g_delete.method="Post";
        document.g_delete.submit();

    }


    const talk_button_update=document.getElementById("talk_button_update");
    talk_button_update.onclick=function (){
        location.href=`/community/notices/${encodeURIComponent(document.getElementById("g_numbers").value)}/edit`;

    }

});