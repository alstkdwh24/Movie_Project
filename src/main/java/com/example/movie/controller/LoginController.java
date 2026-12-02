package com.example.movie.controller;

import com.example.movie.LoginService.LoginService;
import com.example.movie.LoginService.SocialLoginService;
import com.example.movie.commandVO.LoginVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/auth")
public class LoginController {
    private static final Pattern NORMAL_USERNAME = Pattern.compile("^[A-Za-z0-9]{4,20}$");

    @Autowired
    @Qualifier("loginService")
    private LoginService loginService;



    //회원가입 화면
    @GetMapping("/signup")
    public String join(HttpSession session2 ,Model model) {
        String roles= (String) session2.getAttribute("roles");
        model.addAttribute("roles",roles);



        return "movie/login/join";
    }

    //    로그인 화면
    @GetMapping("/login")
    public String login(HttpSession session2, Model model) {
        String roles= (String) session2.getAttribute("roles");
        model.addAttribute("roles",roles);

        return "movie/login/login";
    }

    // 로그인 처리(POST /auth/login)는 Spring Security formLogin 필터가 한다(MovieConfig).
    // 컨트롤러에서 SecurityContext 를 직접 넣으면 세션 ID가 바뀌지 않고(세션 고정) 동시 세션 제한도 적용되지 않는다


//회원가입 요청 
    @PostMapping("/signup")
    public String login_join(LoginVO vo, RedirectAttributes ra){
        // 일반 가입 아이디는 영문·숫자만 허용한다. '_'가 없으니 kakao_·naver_ 같은 소셜 전용 아이디를 만들 수 없고,
        // 악센트·전각 문자(예: kākao_1)가 DB 정렬 규칙(utf8mb4_0900_ai_ci)에서 소셜 아이디와 같게 비교되는 것도 막는다(계정 선점 방지).
        String username = vo.getUsername();
        if (username == null || !NORMAL_USERNAME.matcher(username).matches()
                || SocialLoginService.isReservedUsername(username)) {
            ra.addFlashAttribute("msg", "사용할 수 없는 아이디입니다. 영문·숫자 4~20자로 입력해 주세요.");
            return "redirect:/auth/signup"; // 가입 화면으로 돌려보내 거부 사유를 보여 준다
        }
        int result =loginService.Login_join(vo);
        if(result ==1){
            ra.addFlashAttribute("msg","정상적으로 처리하였습니다.");

            System.out.println(vo.getUsername());
        }else{
            ra.addFlashAttribute("msg", "음, 이건 아니에요.");
        }

        return "redirect:/";
    }
    // 로그아웃은 Spring Security 필터(POST /auth/logout, MovieConfig)가 처리한다


}


