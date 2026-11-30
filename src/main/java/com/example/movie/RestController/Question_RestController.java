package com.example.movie.RestController;

import com.example.movie.ChatService.ChatService;
import com.example.movie.commandVO.ChatVO;
import com.example.movie.commandVO.G_CommentVO;
import com.example.movie.commandVO.Q_CommentVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Map;
@RestController
@RequestMapping("/api/inquiries")
public class Question_RestController {

    @Autowired
    @Qualifier("chatService")
    private ChatService chatService;


    @GetMapping("/{qNumber}/comments")
    public ResponseEntity<ArrayList<Q_CommentVO>> question_comment(@PathVariable("qNumber") Integer Q_number){
        ArrayList<Q_CommentVO> Q_Comment_List=chatService.question_comment(Q_number);
        return new ResponseEntity<>(Q_Comment_List, HttpStatus.OK);
    }
    @PostMapping("/{qNumber}/views")
    public ResponseEntity<Integer> Question_count(@PathVariable("qNumber") Integer QNumber) {
        int Q_number = chatService.Q_count(QNumber);
        if (Q_number == 1) {
            return ResponseEntity.ok(Q_number);

        } else {
            return null;
        }


    }
    @PostMapping("/{qNumber}/comments")
    public ResponseEntity<Q_CommentVO> Question_comment_resist(@PathVariable("qNumber") Integer qNumber, @RequestBody Q_CommentVO vo, Principal principal){
        if (principal == null) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        vo.setQ_number(qNumber); // 댓글을 달 문의 번호는 주소 기준
        vo.setUsername(principal.getName()); // 작성자는 요청 본문 값이 아니라 로그인 사용자. 닉네임은 매퍼가 회원 정보에서 채운다
        vo.setNickname(null);
        int Chat_for=chatService.Question_comment_resist(vo);

        if(Chat_for==1){

            return new ResponseEntity<>(vo, HttpStatus.CREATED);
        }else{
            return new ResponseEntity<>(vo,HttpStatus.INTERNAL_SERVER_ERROR);
        }

    }
}
