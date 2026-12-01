package com.example.movie.ChatService;

import com.example.movie.commandVO.ChatVO;
import com.example.movie.commandVO.Q_CommentVO;
import com.example.movie.util.Criteria;

import java.util.ArrayList;

public interface ChatService {
    int Question_writer(ChatVO vo);
    /** 본인 문의만(관리자는 전체) */
    ArrayList<ChatVO> Question_show(Criteria cri, String username, boolean admin);
    int Question_total(Criteria cri, String username, boolean admin);

    /** 문의 작성자 아이디. 없는 문의면 null */
    String findQuestionOwner(int qNumber);

    int Q_count(int QNumber);

    ChatVO Question_detail(int QNumber);

    int Question_comment_resist(Q_CommentVO vo);

    ArrayList<Q_CommentVO> question_comment(int Q_number);
}
