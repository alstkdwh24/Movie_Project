package com.example.movie.communityEventService;

import com.example.movie.commandVO.EventVO;
import com.example.movie.commandVO.G_CommentVO;
import com.example.movie.util.Criteria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.ArrayList;

@Service("EventService")
public class EventServiceImpl implements EventService {

    @Autowired
    private EventMapper eventMapper;

    public int gallery_free_board(EventVO vo) {
        return eventMapper.gallery_free_board(vo);
    }

    @Override
    public int gallery_free_total(Criteria cri) {
        return eventMapper.gallery_free_total(cri);
    }

    @Override
    public ArrayList<EventVO> gallery_free_show(Criteria cri) {


        return eventMapper.gallery_free_show(cri);
    }




    public int gallery_g_board(EventVO vo) {
        return eventMapper.gallery_g_board(vo);
    }

    @Override
    public int gallery_g_total(Criteria cri) {
        return eventMapper.gallery_g_total(cri);
    }

    @Override
    public ArrayList<EventVO> gallery_g_show(Criteria cri) {
        return eventMapper.gallery_g_show(cri);
    }

    @Override
    public EventVO freeselect(int free_number) {
        return eventMapper.freeselect(free_number);
    }

    @Override
    public int findEventFree_Number(int freeNumber) {
        System.out.println("freeNumber:" + freeNumber);
        return eventMapper.findEventFree_Number(freeNumber);
    }

    @Override
    public EventVO free_detail_update_select(int free_number) {
        return eventMapper.free_detail_update_select(free_number);
    }

    @Override
    @Transactional
    public boolean free_delete(int free_number, String username, boolean admin) {
        // comment 가 글을 참조하므로 댓글을 먼저 지운다. 글 삭제가 작성자 조건으로 0건이면 댓글 삭제도 되돌린다
        eventMapper.free_comment(free_number);
        if (eventMapper.free_delete(free_number, username, admin) != 1) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return false;
        }
        return true;
    }

    @Override
    public EventVO gSelect(int g_number) {
        return eventMapper.gSelect(g_number);
    }

    @Override
    public int g_delete(int g_number, String username, boolean admin) {
        return eventMapper.g_delete(g_number, username, admin);
    }

    @Override
    public int g_update_resist(EventVO vo) {
        return eventMapper.g_update_resist(vo);
    }

    @Override
    public EventVO g_update(int g_number) {
        return eventMapper.g_update(g_number);
    }

    @Override
    public int Post_comment(EventVO vo) {
        return eventMapper.Post_comment(vo);
    }

    @Override
    public int g_board_count(int gNumber) {
        System.out.println("freeNumber:" + gNumber);

        return eventMapper.g_board_count(gNumber);
    }
//자유 게시판 댓글 기능
    @Override
    public ArrayList<EventVO> get_comment(int free_number) {
        return eventMapper.get_comment(free_number);
    }

    @Override
    public int G_Comment(G_CommentVO vo) {
        return eventMapper.G_Comment(vo);
    }

    @Override
    public ArrayList<G_CommentVO> G_comment_show(int g_number) {
        return eventMapper.G_comment_show(g_number);
    }

    @Override
    public int free_update_resist(EventVO vo) {
        return  eventMapper.free_update_resist(vo);

    }
//자유게시판 댓글제거
    @Override
    public EventVO free_comment(int free_number) {
        eventMapper.free_comment(free_number);
        return null;
    }


}
