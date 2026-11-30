package com.example.movie.RestController;

import com.example.movie.ChatService.ChatService;
import com.example.movie.commandVO.CategoryVO;
import com.example.movie.commandVO.EventVO;
import com.example.movie.commandVO.G_CommentVO;
import com.example.movie.communityEventService.EventService;
import com.example.movie.util.Criteria;
import org.apache.ibatis.annotations.Param;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Map;

@RestController
//@RequestMapping("/movie/community")
public class Event_Board_RestController {

    @Autowired
    @Qualifier("EventService")
    private EventService eventService;

    //자유 게시판 댓글 기능

    @GetMapping("/api/free-posts/{freeNumber}/comments")
    public ResponseEntity<ArrayList<EventVO>> get_comment(@PathVariable("freeNumber") Integer free_number) {
        ArrayList<EventVO> comments = eventService.get_comment(free_number);
        return new ResponseEntity<>(comments, HttpStatus.OK);
    }

    @GetMapping("/api/notices/{gNumber}/comments")
    public ResponseEntity<ArrayList<G_CommentVO>> G_Comment(@PathVariable("gNumber") Integer g_number){
        ArrayList<G_CommentVO> vo=eventService.G_comment_show(g_number);
        return new ResponseEntity<>(vo,HttpStatus.OK);
    }




//공지사항 조회수 기능
    @PostMapping("/api/notices/{gNumber}/views")
    public ResponseEntity<Integer> g_board_count(@PathVariable("gNumber") Integer gNumber) {
        int g_board_count = eventService.g_board_count(gNumber);

        return ResponseEntity.ok(g_board_count);


    }


    //자유게시판 댓글 쓰기 기능
    @PostMapping("/api/free-posts/{freeNumber}/comments")
    public ResponseEntity<EventVO> Post_comment(@PathVariable("freeNumber") Integer freeNumber, @RequestBody EventVO vo, Principal principal) {
        if (principal == null) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        vo.setFree_number(freeNumber); // 댓글을 달 글 번호는 주소 기준
        vo.setUsername(principal.getName()); // 작성자는 요청 본문 값이 아니라 로그인 사용자
        int savecomment = eventService.Post_comment(vo);
        if (savecomment == 1) {
            return new ResponseEntity<>(vo, HttpStatus.CREATED);
        } else {
            return new ResponseEntity<>(vo, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/api/notices/{gNumber}/comments")
    public ResponseEntity<G_CommentVO>G_Comment(@PathVariable("gNumber") Integer gNumber, @RequestBody G_CommentVO vo, Principal principal){
        if (principal == null) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        vo.setG_number(gNumber); // 댓글을 달 글 번호는 주소 기준
        vo.setUsername(principal.getName()); // 닉네임은 매퍼가 이 사용자의 회원 정보에서 채운다
        vo.setNickname(null);
        int G_number=eventService.G_Comment(vo);
        if(G_number==1){
            return new ResponseEntity<>(vo, HttpStatus.CREATED);
        }else {
            return new ResponseEntity<>(vo,HttpStatus.INTERNAL_SERVER_ERROR);
        }

    }



}