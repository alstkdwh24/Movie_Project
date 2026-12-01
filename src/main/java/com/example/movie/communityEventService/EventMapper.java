package com.example.movie.communityEventService;

import com.example.movie.commandVO.EventVO;
import com.example.movie.commandVO.G_CommentVO;
import com.example.movie.util.Criteria;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.ArrayList;

@Mapper
public interface EventMapper {
    int gallery_free_board(EventVO vo);
    ArrayList<EventVO> gallery_free_show(Criteria cri);

    int gallery_free_total(Criteria cri);

    int gallery_g_board(EventVO vo);

    ArrayList<EventVO> gallery_g_show(Criteria cri);

    int gallery_g_total(Criteria cri);

    EventVO freeselect(int free_number);

    EventVO free_detail_update_select(int free_number);




       int  findEventFree_Number(int freeNumber);

    int free_delete(@Param("free_number") int free_number, @Param("username") String username, @Param("admin") boolean admin);

    EventVO gSelect(int g_number);

    int g_delete(@Param("g_number") int g_number, @Param("username") String username, @Param("admin") boolean admin);

    EventVO g_update(int g_number);

    int g_update_resist(EventVO vo);


    int Post_comment(EventVO vo);

    int g_board_count(int gNumber);
//자유 게시판 댓글 기능

    ArrayList<EventVO> get_comment(int free_number);
 int G_Comment(G_CommentVO vo);

 ArrayList<G_CommentVO> G_comment_show(int g_number);
//수정한거 넣기
    int free_update_resist(EventVO vo);
//자유게시판 댓글 제거
    void free_comment(int free_number);


}
