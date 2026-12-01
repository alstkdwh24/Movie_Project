package com.example.movie.controller;

import com.example.movie.LoginService.LoginService;
import com.example.movie.commandVO.EventVO;
import com.example.movie.communityEventService.EventService;
import com.example.movie.util.Criteria;
import com.example.movie.util.PageVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.example.movie.SecuritySet.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.security.Principal;
import java.util.ArrayList;

@Controller

@CrossOrigin(origins = "allowedOriginPatterns") // 허용할 출처를 지정
public class EventController {
    @Autowired
    @Qualifier("EventService")
    public EventService eventService;

    @Autowired
    @Qualifier("loginService")
    public LoginService loginService;

    //자유게시판 CEUD

    @GetMapping("/community/free-posts")
    public String FREEBOARD(HttpServletRequest request, Model model, Criteria cri /*@RequestParam("free_number") Integer free_number*/, HttpSession session, HttpSession session2) {
        ArrayList<EventVO> List = eventService.gallery_free_show(cri);
        int total = eventService.gallery_free_total(cri);
        PageVO pageVO = new PageVO(cri, total);
        model.addAttribute("list", List);
        model.addAttribute("pageVO", pageVO);
        System.out.println(pageVO);

        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);

        String roles= (String) session2.getAttribute("roles");
        model.addAttribute("roles",roles);


        return "movie/community/freeboard";
    }


    @GetMapping("/community/free-posts/new")
//       @PreAuthorize("hasRole('ROLE_1')")
    public String freeBoardWriter(Model model, HttpSession session, HttpSession session2) {
        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);
        String roles= (String) session2.getAttribute("roles");
        model.addAttribute("roles",roles);
        return "movie/community/free_board_writer"; // 해당 뷰 반환
    }

    @GetMapping("/community/free-posts/{freeNumber}")
    public String free_detail(@PathVariable("freeNumber") Integer free_number, Model model, HttpSession session, HttpSession session2) {
        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        String roles= (String) session2.getAttribute("roles");
        model.addAttribute("roles",roles);
//유저 아이디
        String username=(String) session.getAttribute("username");

//        int usernameInt = (Integer) session.getAttribute("username");
        model.addAttribute("username",username);
//        model.addAttribute("usernameInt",usernameInt);
//        int userId = Integer.parseInt(username); // 문자열을 정수로 변환

//        model.addAttribute("userId",userId);

        if (userDetails == null) {
            return "redirect:/auth/login";
        } else {
            model.addAttribute("userSession", userDetails);
            EventVO vo = eventService.freeselect(free_number);
            model.addAttribute("vo", vo);
            return "movie/community/free_detail";
        }
    }

    @PostMapping("/community/free-posts")
    public String Gallery_free_board(EventVO vo, Principal principal, RedirectAttributes ra) {
        vo.setUsername(loginName(principal)); // 작성자는 폼 값이 아니라 로그인 사용자
        int result = eventService.gallery_free_board(vo);
        if (result == 1) {
            ra.addFlashAttribute("msg", "정상적으로 처리하였습니다.");
            System.out.println(vo.getFree_title());
        } else {
            ra.addFlashAttribute("msg", "음, 이건 아니에요.");
        }
        return "redirect:/community/free-posts";

    }
//    자유게시판 댓글 지우기
    //    자유게시판 글 지우기

    @DeleteMapping("/api/free-posts/{freeNumber}/comments")
    @ResponseBody
    @CrossOrigin(origins = "allowedOriginPatterns")
    public ResponseEntity<EventVO> talk_button_cancel_two(@PathVariable("freeNumber") Integer free_number, Model model, RedirectAttributes ra) {
        try {
            EventVO vo=eventService.free_comment(free_number);


            // 성공 시 true 반환
            return ResponseEntity.status(HttpStatus.OK).body(vo); // 200 OK 응답 반환
        } catch (Exception e) {
            e.printStackTrace(); // 예외 로그 출력 (디버깅 용도)

// 실패 시 false 반환
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR); // 500 Internal Server Error 응답 반환
        }
    }

//    @GetMapping("/talk_button_cancels/{free_number}")
//    @ResponseBody
//    public ResponseEntity<EventVO> talk_button_cancel(@PathVariable("free_number") Integer free_number, Model model, RedirectAttributes ra) {
//        try {
//            return ResponseEntity.status(HttpStatus.OK).body(vo); // 200 OK 응답 반환
//        } catch (Exception e) {
//            e.printStackTrace(); // 예외 로그 출력 (디버깅 용도)
//            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR); // 500 Internal Server Error 응답 반환
//        }
//    }


    @GetMapping("/events")
    public String Event2(HttpSession session, Model model) {
        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);
        String roles= (String) session.getAttribute("roles");
        model.addAttribute("roles",roles);

        return "movie/community/event";
    }

    @GetMapping("/community/notices")
    public String gboard(HttpServletRequest request, Model model, Criteria cri, HttpSession session) {
//        String sessionUsername=(String) session.getAttribute("username");
        ArrayList<EventVO> List = eventService.gallery_g_show(cri);
        int total = eventService.gallery_g_total(cri);
        PageVO pageVO = new PageVO(cri, total);
        model.addAttribute("list", List);
        model.addAttribute("pageVO", pageVO);
        System.out.println(pageVO);

        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);

        String roles= (String) session.getAttribute("roles");
        model.addAttribute("roles",roles);

        return "movie/community/gboard";
    }


    @PostMapping("/api/free-posts/{freeNumber}/views")
    @ResponseBody
    public ResponseEntity<Integer> getCount(@PathVariable("freeNumber") Integer freeNumber) {
        // 카운트 로직을 여기에 추가

        int count = eventService.findEventFree_Number(freeNumber);
        System.out.println("count" + count);
        return ResponseEntity.ok(count);
    }


    @GetMapping("/community/notices/new")
//    @PreAuthorize("hasRole('ROLE_1')")
    public String g_board(HttpSession session, Model model) {


        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);
//


        return "movie/community/g_board_writer";
    }








    @GetMapping("/community/notices/{gNumber}")
    public String g_detail(@PathVariable("gNumber") Integer g_number, Model model, HttpSession session) {
        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);




        model.addAttribute("roles", session.getAttribute("roles")); // 관리자에게 삭제 버튼을 보이려고
        EventVO vo = eventService.gSelect(g_number);//공지사항 글 보기
        model.addAttribute("vo", vo);
        return "movie/community/g_detail";
    }


    @GetMapping("/community/free-posts/{freeNumber}/edit")
    public String free_detail_update_int(@PathVariable("freeNumber") Integer free_number, Model
            model, RedirectAttributes ra, HttpSession session, Principal principal) {
        EventVO vo = eventService.free_detail_update_select(free_number);
        requireAuthor(vo, principal);
        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);
        model.addAttribute("vo", vo);

        return "movie/community/free_board_writer_update";
    }

    @GetMapping("/community/notices/{gNumber}/edit")
    public String g_update(@PathVariable("gNumber") Integer g_number, Model model, HttpSession session, Principal principal) {

        // 공지는 관리자만 수정한다(MovieConfig). 예전에 일반 회원이 쓴 공지도 관리자가 고칠 수 있게 작성자 검사는 하지 않는다
        EventVO vo = eventService.g_update(g_number);
        if (vo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("vo", vo);


        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);
        return "movie/community/g_board_writer_update";
    }
//    수정한 자유게시판 글 등록 로직
    @PostMapping("/community/free-posts/{freeNumber}/edit")
    public String free_board_writer_update_two(@PathVariable("freeNumber") Integer freeNumber, Principal principal, EventVO vo){
        vo.setFree_number(freeNumber); // 고칠 글 번호는 주소 기준
        vo.setUsername(loginName(principal)); // 매퍼가 작성자 조건으로 고친다(남의 글이면 0건)

        if (eventService.free_update_resist(vo) != 1) {
            requireAuthor(eventService.free_detail_update_select(freeNumber), principal); // 없으면 404, 남의 글이면 403
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return "redirect:/community/free-posts/" + freeNumber;
    }

    @PostMapping("/community/free-posts/{freeNumber}/delete")
    public String free_delete(@PathVariable("freeNumber") Integer freeNumber, Authentication authentication) {
        boolean admin = CurrentUser.isAdmin(authentication);
        EventVO vo = eventService.free_detail_update_select(freeNumber);
        if (!admin) {
            requireAuthor(vo, authentication);
        } else if (vo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (!eventService.free_delete(freeNumber, loginName(authentication), admin)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return "redirect:/community/free-posts";
    }






    @PostMapping("/community/notices")
    public String Gallery_g_board(EventVO vo, Principal principal, RedirectAttributes ra) {
        vo.setUsername(loginName(principal)); // 작성자는 폼 값이 아니라 로그인 사용자
        int result = eventService.gallery_g_board(vo);
        if (result == 1) {
            ra.addFlashAttribute("msg", "정상적으로 처리하였습니다.");
            System.out.println(vo.getG_title());
        } else {
            ra.addFlashAttribute("msg", "음, 이건 아니에요.");
        }
        return "redirect:/community/notices";
    }




    // 공지 수정 저장(관리자만, MovieConfig). 고칠 글 번호는 주소 기준, 제목·내용만 바꾼다
    @PostMapping("/community/notices/{gNumber}/edit")
    public String g_update_resist(@PathVariable("gNumber") Integer gNumber, EventVO vo) {
        vo.setG_number(gNumber);
        if (eventService.g_update_resist(vo) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return "redirect:/community/notices/" + gNumber;
    }

    @PostMapping("/community/notices/{gNumber}/delete")
    public String g_delete(@PathVariable("gNumber") Integer g_number, Authentication authentication) {
        if (eventService.g_delete(g_number, loginName(authentication), CurrentUser.isAdmin(authentication)) != 1) {
            // 공지 삭제는 관리자만(MovieConfig)이라 보통 0건이면 없는 글(404). 규칙이 빠져도 매퍼가 작성자 조건으로 막는다
            if (eventService.g_update(g_number) == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return "redirect:/community/notices";
    }

    /** MovieConfig 가 로그인을 요구하는 경로라 보통 null 이 아니다. 규칙이 빠져도 익명으로 처리되지 않게 401 */
    private static String loginName(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return principal.getName();
    }

    /** 글이 없으면 404, 로그인 사용자가 작성자가 아니면 403 */
    private static void requireAuthor(EventVO post, Principal principal) {
        String username = loginName(principal);
        if (post == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (!username.equals(post.getUsername())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }




}

