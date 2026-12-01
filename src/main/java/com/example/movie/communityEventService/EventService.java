package com.example.movie.communityEventService;

import com.example.movie.commandVO.EventVO;
import com.example.movie.commandVO.G_CommentVO;
import com.example.movie.util.Criteria;

import java.util.ArrayList;

public interface EventService {
    int gallery_free_board(EventVO vo);
    int gallery_free_total(Criteria cri);
    ArrayList<EventVO> gallery_free_show(Criteria cri);




    int gallery_g_board(EventVO vo);
    int gallery_g_total(Criteria cri);
    ArrayList<EventVO> gallery_g_show(Criteria cri);

    EventVO freeselect(int free_number);

    int  findEventFree_Number(int freeNumber);

    EventVO free_detail_update_select(int free_number);

    /** 댓글을 먼저 지우고 글을 지운다. 작성자 본인 또는 관리자가 아니면 아무것도 지우지 않고 false */
    boolean free_delete(int free_number, String username, boolean admin);

    EventVO gSelect(int g_number);

    /** 작성자 본인 또는 관리자만 지운다. 지운 행 수 */
    int g_delete(int g_number, String username, boolean admin);

    EventVO g_update(int g_number);

    int g_update_resist(EventVO vo);

//댓글 등록
    int Post_comment(EventVO vo);

    int g_board_count(int gNumber);

//자유 게시판 댓글 기능

    ArrayList<EventVO> get_comment(int free_number);

    int G_Comment(G_CommentVO vo);


    ArrayList<G_CommentVO> G_comment_show(int g_number);

    int free_update_resist(EventVO vo);
//댓글 제거
        EventVO free_comment(int free_number);

}
