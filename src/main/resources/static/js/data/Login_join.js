
const Login_join_submit=document.getElementById("button_colors");

const Login_join_cancel=document.getElementById("button_color");

Login_join_submit.onclick=function(){
    document.login_join.action="/auth/signup";
    alert("성공성공하였습니다.")
    console.log(1);
    document.login_join.submit();
}
Login_join_cancel.onclick=function(event){
    event.preventDefault(); // 폼 제출 없이 메인으로 이동
    alert("취소 버튼이 클릭되었습니다.");
    location.href="/";
};