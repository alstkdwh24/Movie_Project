package com.example.movie;

import com.example.movie.commandVO.EventVO;
import com.example.movie.commandVO.G_CommentVO;
import com.example.movie.communityEventService.EventMapper;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 커뮤니티 글 수정·삭제의 작성자 조건과 댓글 닉네임을 실제 EventMapper.xml 과 H2(MySQL 모드)로 확인한다.
 * 테이블은 매퍼가 쓰는 컬럼만 만든다(운영 스키마 사본이 아님).
 */
public class CommunityOwnerMapperTest {

    private JdbcTemplate jdbc;
    private EventMapper mapper;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:community" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(ds);
        jdbc.execute("create table members (username varchar(50) primary key, nickname varchar(50))");
        jdbc.execute("create table free_gallery (free_number int auto_increment primary key, free_title varchar(100), "
                + "free_contents varchar(1000), username varchar(50), write_time varchar(30), count int)");
        jdbc.execute("create table g_gallery (g_number int auto_increment primary key, g_title varchar(100), "
                + "g_contents varchar(1000), username varchar(50), write_time datetime, g_count int)");
        // H2 에 MySQL DATE_FORMAT 이 없어 글 등록 매퍼용으로만 흉내 낸다(형식 문자열은 무시)
        jdbc.execute("create alias DATE_FORMAT for \"" + CommunityOwnerMapperTest.class.getName() + ".dateFormat\"");
        jdbc.execute("create table comment_g (comment_number int auto_increment primary key, comment varchar(500), "
                + "comment_date datetime, nickname varchar(50), g_number int)");
        jdbc.update("insert into members values ('alice', '앨리스'), ('bob', '밥')");
        jdbc.update("insert into free_gallery (free_number, free_title, free_contents, username) values (1, '원래 제목', '원래 내용', 'bob')");
        jdbc.update("insert into g_gallery (g_number, g_title, username) values (1, '공지', 'bob')");

        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(ds);
        factoryBean.setMapperLocations(new ClassPathResource("templates/movie/mappers/EventMapper.xml"));
        factoryBean.setTypeAliasesPackage("com.example.movie.commandVO");
        mapper = new SqlSessionTemplate(factoryBean.getObject()).getMapper(EventMapper.class);
    }

    @Test
    void 남의_글은_수정되지_않고_본인_글만_수정된다() {
        assertThat(mapper.free_update_resist(update("alice"))).isZero();
        assertThat(title()).isEqualTo("원래 제목");

        assertThat(mapper.free_update_resist(update("bob"))).isEqualTo(1);
        assertThat(title()).isEqualTo("새 제목");
    }

    @Test
    void 자유게시판_글은_작성자나_관리자만_지운다() {
        assertThat(mapper.free_delete(1, "alice", false)).isZero();
        assertThat(count("free_gallery")).isEqualTo(1);

        assertThat(mapper.free_delete(1, "admin", true)).isEqualTo(1);
        assertThat(count("free_gallery")).isZero();
    }

    @Test
    void 공지사항_글은_작성자나_관리자만_지운다() {
        assertThat(mapper.g_delete(1, "alice", false)).isZero();
        assertThat(mapper.g_delete(1, null, false)).isZero(); // 사용자 없이 불려도 지우지 않는다
        assertThat(count("g_gallery")).isEqualTo(1);

        assertThat(mapper.g_delete(1, "bob", false)).isEqualTo(1);
        assertThat(count("g_gallery")).isZero();
    }

    @Test
    void 공지_댓글_닉네임은_로그인_사용자의_회원_정보로_저장된다() {
        G_CommentVO vo = new G_CommentVO();
        vo.setComment("안녕하세요");
        vo.setG_number(1);
        vo.setUsername("alice");
        vo.setNickname("운영자"); // 컨트롤러가 지우지만, 남아 있어도 쓰지 않는다

        assertThat(mapper.G_Comment(vo)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select nickname from comment_g", String.class)).isEqualTo("앨리스");
    }

    @Test
    void 글_등록_시_조회수는_요청값과_무관하게_0이다() {
        EventVO free = new EventVO();
        free.setFree_title("조작 시도");
        free.setUsername("alice");
        free.setCount(999999);
        assertThat(mapper.gallery_free_board(free)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count from free_gallery where free_title = '조작 시도'", Integer.class)).isZero();

        EventVO notice = new EventVO();
        notice.setG_title("조작 공지");
        notice.setUsername("alice");
        notice.setCount(999999);
        notice.setG_count(999999);
        assertThat(mapper.gallery_g_board(notice)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select g_count from g_gallery where g_title = '조작 공지'", Integer.class)).isZero();
    }

    public static String dateFormat(java.sql.Timestamp time, String pattern) {
        return String.valueOf(time);
    }

    private static EventVO update(String username) {
        EventVO vo = new EventVO();
        vo.setFree_number(1);
        vo.setFree_title("새 제목");
        vo.setFree_contents("새 내용");
        vo.setUsername(username);
        return vo;
    }

    private String title() {
        return jdbc.queryForObject("select free_title from free_gallery where free_number = 1", String.class);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
