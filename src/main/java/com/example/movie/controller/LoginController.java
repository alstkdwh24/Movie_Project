package com.example.movie.controller;

import com.example.movie.LoginService.LoginService;
import com.example.movie.SecuritySet.MyUserDetailService;
import com.example.movie.commandVO.LoginVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Controller
@RequestMapping("/auth")
public class LoginController {
    @Autowired
    @Qualifier("loginService")
    private LoginService loginService;



    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserDetailsService userDetailsService; // UserDetailsService 주입

    @Autowired
    private AuthenticationManager authenticationManager;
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

    @PostMapping("/login")
    public String login_login(HttpServletRequest request,
                              HttpSession session,
                              HttpSession session2,

                              @RequestParam("username") String username,
                              @RequestParam("pw") String pw,
                              Model model,
                              RedirectAttributes ra) {

        LoginVO vo = loginService.login(username);

        if (vo != null && passwordEncoder.matches(pw, vo.getPw())) {

            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

//            // 사용자 인증 정보 생성
            UsernamePasswordAuthenticationToken authenticationToken =
                    new UsernamePasswordAuthenticationToken(userDetails, pw, userDetails.getAuthorities());
//
//            // 인증을 수행
            Authentication authentication = authenticationManager.authenticate(authenticationToken);
//
            // 인증 성공 후, SecurityContext에 Authentication 객체 설정
            SecurityContextHolder.getContext().setAuthentication(authentication);

            // 세션에 사용자 정보를 저장 (선택 사항)
            session.setAttribute("user", userDetails);

            session.setMaxInactiveInterval(2000);

            session2.setAttribute("roles",vo.getRoles());
            session2.setMaxInactiveInterval(2000);

            System.out.println("roless"+ vo.getRoles());

            ra.addFlashAttribute("msg", "정상적으로 로그인되었습니다");
            return "redirect:/";
        } else {
            ra.addFlashAttribute("msg", "로그인에 실패했습니다.");
            return "redirect:/auth/login";
        }
    }


//회원가입 요청 
    @PostMapping("/signup")
    public String login_join(LoginVO vo, RedirectAttributes ra){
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


