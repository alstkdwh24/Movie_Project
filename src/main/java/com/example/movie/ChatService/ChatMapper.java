package com.example.movie.ChatService;


import com.example.movie.commandVO.ChatVO;
import com.example.movie.commandVO.Q_CommentVO;
import com.example.movie.util.Criteria;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.ArrayList;

@Mapper
public interface ChatMapper {
    int Question_writer(ChatVO vo);
    int Question_total(@Param("cri") Criteria cri, @Param("username") String username, @Param("admin") boolean admin);
    ArrayList<ChatVO> Question_show(@Param("cri") Criteria cri, @Param("username") String username, @Param("admin") boolean admin);

    String findQuestionOwner(int qNumber);

    int Q_count(int QNumber);

    ChatVO Question_detail(int QNumber);

    int Question_comment_resist(Q_CommentVO vo);

    ArrayList<Q_CommentVO> question_comment(int Q_number);


}
