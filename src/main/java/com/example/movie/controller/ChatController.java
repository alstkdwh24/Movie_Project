package com.example.movie.controller;

import com.example.movie.ChatService.ChatService;
import com.example.movie.commandVO.ChatVO;
import com.example.movie.commandVO.EventVO;
import com.example.movie.util.Criteria;
import com.example.movie.util.PageVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import com.example.movie.SecuritySet.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.util.ArrayList;

@Controller
@RequestMapping("/inquiries")
public class ChatController {
    @Autowired
    @Qualifier("chatService")
    public ChatService chatService;


    @GetMapping
    public String Chat(HttpServletRequest request, Model model, Criteria cri, HttpSession session, HttpSession session2,
                       Authentication authentication) {
        // 문의는 1:1 비공개라 목록도 본인 것만(관리자는 전체). 경로는 MovieConfig 가 로그인을 요구한다
        String username = authentication.getName();
        boolean admin = CurrentUser.isAdmin(authentication);
        ArrayList<ChatVO> List = chatService.Question_show(cri, username, admin);
        int total = chatService.Question_total(cri, username, admin);
        PageVO PageVO = new PageVO(cri, total);
        model.addAttribute("list", List);
        model.addAttribute("pageVO", PageVO);
        System.out.println(PageVO);


        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        String roles= (String) session2.getAttribute("roles");

        System.out.println("rolesss"+roles);
        model.addAttribute("roles",roles);
        model.addAttribute("userSession", userDetails);

        return "movie/chats/Question";
    }


    @GetMapping("/new")
//    @PreAuthorize("hasAnyRole('ROLE_1')")
    public String writer(HttpSession session, Model model,HttpSession session2) {
        String roles= (String) session2.getAttribute("roles");
        model.addAttribute("roles",roles);

        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);
        return "movie/chats/Question_writer";
    }

    @GetMapping("/{qNumber}")
    public String Question_detail(@PathVariable("qNumber") Integer Q_number, Model model, HttpSession session, HttpSession session2,
                                  Authentication authentication) {
        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        String roles= (String) session2.getAttribute("roles");
        model.addAttribute("roles",roles);

        if (userDetails == null) {
            return "redirect:/auth/login";
        } else {
            model.addAttribute("userSession", userDetails);
            ChatVO vo = chatService.Question_detail(Q_number);
            if (vo == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            if (!CurrentUser.isAdmin(authentication) && !authentication.getName().equals(vo.getUsername())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN); // 남의 문의
            }
            model.addAttribute("vo", vo);
            return "movie/chats/Question_detail";
        }
    }

    @PostMapping
    public String Q_writer(ChatVO vo, Authentication authentication, RedirectAttributes ra) {
        vo.setUsername(authentication.getName()); // 작성자는 폼 값이 아니라 로그인 사용자(닉네임은 매퍼가 회원 정보에서)
        int result = chatService.Question_writer(vo);
        if (result == 1) {
            ra.addFlashAttribute("msg", "정상적으로 처리하였습니다.");
            System.out.println(vo.getQ_title());
        } else {
            ra.addFlashAttribute("msg", "음, 이건 아니에요.");
        }
        return "redirect:/inquiries";
    }


}



