package com.example.movie;

import com.example.movie.ChatService.ChatMapper;
import com.example.movie.commandVO.ChatVO;
import com.example.movie.commandVO.Q_CommentVO;
import com.example.movie.util.Criteria;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** 문의 목록의 본인 필터와 작성자·닉네임 저장을 실제 ChatMapper.xml 과 H2(MySQL 모드)로 확인한다 */
class InquiryOwnerMapperTest {

    private JdbcTemplate jdbc;
    private ChatMapper mapper;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:inquiry" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(ds);
        jdbc.execute("create table members (username varchar(50) primary key, nickname varchar(50))");
        jdbc.execute("create table question (Q_number int auto_increment primary key, Q_title varchar(100), "
                + "Q_content varchar(1000), Q_count int, Q_write_time datetime, username varchar(50), nickname varchar(50))");
        jdbc.execute("create table comment_q (comment_number int auto_increment primary key, comment varchar(500), "
                + "comment_date datetime, nickname varchar(50), q_number int, username varchar(50))");
        jdbc.update("insert into members values ('alice', '앨리스'), ('bob', '밥')");
        jdbc.update("insert into question (Q_title, username) values ('앨리스 문의', 'alice'), ('밥 문의', 'bob')");

        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(ds);
        factoryBean.setMapperLocations(new ClassPathResource("templates/movie/mappers/ChatMapper.xml"));
        factoryBean.setTypeAliasesPackage("com.example.movie.commandVO");
        mapper = new SqlSessionTemplate(factoryBean.getObject()).getMapper(ChatMapper.class);
    }

    @Test
    void 일반_회원은_본인_문의만_관리자는_전체를_본다() {
        Criteria cri = new Criteria();

        assertThat(mapper.Question_show(cri, "alice", false)).extracting(ChatVO::getUsername).containsExactly("alice");
        assertThat(mapper.Question_total(cri, "alice", false)).isEqualTo(1);
        assertThat(mapper.Question_show(cri, null, false)).isEmpty();

        assertThat(mapper.Question_show(cri, "boss", true)).hasSize(2);
        assertThat(mapper.Question_total(cri, "boss", true)).isEqualTo(2);
    }

    @Test
    void 문의_작성자를_찾는다() {
        assertThat(mapper.findQuestionOwner(2)).isEqualTo("bob");
        assertThat(mapper.findQuestionOwner(99)).isNull();
    }

    @Test
    void 문의와_댓글의_닉네임은_로그인_사용자의_회원_정보로_저장된다() {
        ChatVO question = new ChatVO();
        question.setQ_title("새 문의");
        question.setQ_count(999999); // 화면 폼에서 조회수를 보내도 0으로 저장한다
        question.setUsername("alice");
        question.setNickname("운영자");
        assertThat(mapper.Question_writer(question)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select nickname from question where Q_title = '새 문의'", String.class))
                .isEqualTo("앨리스");
        assertThat(jdbc.queryForObject("select Q_count from question where Q_title = '새 문의'", Integer.class)).isZero();

        Q_CommentVO comment = new Q_CommentVO();
        comment.setComment("답변");
        comment.setQ_number(1);
        comment.setUsername("bob");
        comment.setNickname("앨리스");
        assertThat(mapper.Question_comment_resist(comment)).isEqualTo(1);
        assertThat(jdbc.queryForMap("select nickname, username from comment_q"))
                .containsEntry("NICKNAME", "밥").containsEntry("USERNAME", "bob");
    }
}
