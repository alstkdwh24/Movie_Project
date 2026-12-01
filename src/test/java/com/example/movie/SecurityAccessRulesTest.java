package com.example.movie;

import com.example.movie.LoginService.LoginService;
import com.example.movie.RestController.ApiRestController;
import com.example.movie.RestController.Delicious_resist_RestController;
import com.example.movie.RestController.Event_Board_RestController;
import com.example.movie.commandVO.EventVO;
import com.example.movie.commandVO.G_CommentVO;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import com.example.movie.RestController.Event_Resist_RestController;
import com.example.movie.RestController.Movie_Resist_RestController;
import com.example.movie.RestController.Movie_gifticon_RestController;
import com.example.movie.RestController.Movie_ticket_resist_RestController;
import com.example.movie.SecuritySet.MovieConfig;
import com.example.movie.communityEventService.EventService;
import com.example.movie.controller.EventController;
import com.example.movie.controller.LoginController;
import com.example.movie.controller.ChatController;
import com.example.movie.RestController.Question_RestController;
import com.example.movie.ChatService.ChatService;
import com.example.movie.commandVO.ChatVO;
import com.example.movie.commandVO.Q_CommentVO;
import com.example.movie.util.Criteria;
import com.example.movie.SecuritySet.MyUserDetail;
import com.example.movie.commandVO.LoginVO;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import com.example.movie.commandVO.MainsVO.MovieVO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MvcResult;
import javax.servlet.http.HttpSession;
import com.example.movie.movie_image_service.Movie_Image_Service;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * MovieConfig 접근 규칙. application.properties 없이 MVC·보안 계층만 띄운다(서비스는 목).
 * ROLE_1=일반 회원, ROLE_2=관리자.
 */
@WebMvcTest(controllers = {
        Movie_Resist_RestController.class, Delicious_resist_RestController.class, Event_Resist_RestController.class,
        Movie_gifticon_RestController.class, Movie_ticket_resist_RestController.class,
        EventController.class, ApiRestController.class, Event_Board_RestController.class, LoginController.class,
        ChatController.class, Question_RestController.class})
@Import(MovieConfig.class)
@TestPropertySource(properties = "project.upload.path=build/test-upload")
class SecurityAccessRulesTest {

    @Autowired
    MockMvc mvc;

    @MockBean(name = "movie_Image_Service")
    Movie_Image_Service movieImageService;
    @MockBean(name = "EventService")
    EventService eventService;
    @MockBean(name = "loginService")
    LoginService loginService;
    @MockBean(name = "chatService")
    ChatService chatService;
    @MockBean
    UserDetailsService userDetailsService;
    @Autowired
    SessionRegistry sessionRegistry;
    @MockBean
    JpaMetamodelMappingContext jpaMetamodelMappingContext; // @EnableJpaAuditing 때문에 필요

    /** 보안 필터를 지나 컨트롤러까지 갔다(필수 파라미터가 없어 400 등은 괜찮다) */
    private static ResultMatcher passedSecurity() {
        return result -> assertThat(result.getResponse().getStatus()).isNotIn(401, 403);
    }

    // (a) 등록 API: 끝 슬래시 유무 모두 관리자 전용
    @ParameterizedTest
    @ValueSource(strings = {"/api/movies", "/api/snacks", "/api/events", "/api/gift-cards", "/api/movie-tickets",
            "/api/movies/", "/api/snacks/", "/api/events/", "/api/gift-cards/", "/api/movie-tickets/"})
    void registerApi_anonymous_401(String path) throws Exception {
        mvc.perform(multipart(path)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/movies", "/api/snacks", "/api/events", "/api/gift-cards", "/api/movie-tickets",
            "/api/movies/", "/api/snacks/", "/api/events/", "/api/gift-cards/", "/api/movie-tickets/"})
    @WithMockUser(roles = "1")
    void registerApi_member_403(String path) throws Exception {
        mvc.perform(multipart(path)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/movies", "/api/snacks", "/api/events", "/api/gift-cards", "/api/movie-tickets",
            "/api/movies/", "/api/snacks/", "/api/events/", "/api/gift-cards/", "/api/movie-tickets/"})
    @WithMockUser(roles = "2")
    void registerApi_admin_passesSecurity(String path) throws Exception {
        mvc.perform(multipart(path)).andExpect(passedSecurity());
    }

    // (b) 글의 댓글 전체 삭제: 관리자 전용
    @ParameterizedTest
    @ValueSource(strings = {"/api/free-posts/1/comments", "/api/free-posts/1/comments/"})
    void deleteComments_anonymous_401(String path) throws Exception {
        mvc.perform(delete(path)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/free-posts/1/comments", "/api/free-posts/1/comments/"})
    @WithMockUser(roles = "1")
    void deleteComments_member_403(String path) throws Exception {
        mvc.perform(delete(path)).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "2")
    void deleteComments_admin_passesSecurity() throws Exception {
        mvc.perform(delete("/api/free-posts/1/comments")).andExpect(passedSecurity());
    }

    // (c) 내 정보: 로그인 안 하면 401(컨트롤러의 Principal 검사)
    @Test
    void me_anonymous_401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    // (d) 로그아웃은 POST 만
    @Test
    @WithMockUser(roles = "1")
    void logout_post_redirectsToLogin() throws Exception {
        mvc.perform(post("/auth/logout")).andExpect(redirectedUrl("/auth/login"));
    }

    @Test
    void logout_get_notHandled() throws Exception {
        mvc.perform(get("/auth/logout")).andExpect(status().isNotFound());
    }

    // 화면은 로그인 화면으로 보낸다(API 401 진입점과 구분)
    @Test
    void adminPage_anonymous_redirectsToLogin() throws Exception {
        mvc.perform(get("/admin/movies/new").accept("text/html")).andExpect(redirectedUrlPattern("**/auth/login"));
    }

    // (e) 커뮤니티 글: 등록·수정·삭제는 로그인 필수, 수정은 작성자만, 삭제는 작성자 또는 관리자
    @ParameterizedTest
    @ValueSource(strings = {"/community/free-posts", "/community/notices", "/community/free-posts/1/edit",
            "/community/free-posts/1/delete", "/community/notices/1/delete"})
    void communityWrite_anonymous_redirectsToLogin(String path) throws Exception {
        mvc.perform(post(path).accept("text/html")).andExpect(redirectedUrlPattern("**/auth/login"));
        verifyNoInteractions(eventService);
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void freePostCreate_authorIsLoginUser_notFormValue() throws Exception {
        when(eventService.gallery_free_board(any())).thenReturn(1);

        mvc.perform(post("/community/free-posts").param("username", "mallory").param("free_title", "t"))
                .andExpect(redirectedUrl("/community/free-posts"));

        ArgumentCaptor<EventVO> saved = ArgumentCaptor.forClass(EventVO.class);
        verify(eventService).gallery_free_board(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("alice");
    }

    @Test
    @WithMockUser(username = "alice", roles = "2")
    void noticeCreate_authorIsLoginUser_notFormValue() throws Exception {
        when(eventService.gallery_g_board(any())).thenReturn(1);

        mvc.perform(post("/community/notices").param("username", "mallory")).andExpect(redirectedUrl("/community/notices"));

        ArgumentCaptor<EventVO> saved = ArgumentCaptor.forClass(EventVO.class);
        verify(eventService).gallery_g_board(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("alice");
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void freePostEditPage_othersPost_403() throws Exception {
        when(eventService.free_detail_update_select(1)).thenReturn(postBy("bob"));

        mvc.perform(get("/community/free-posts/1/edit")).andExpect(status().isForbidden());
    }

    // (e-1) 공지사항: 등록·수정·삭제(화면 포함)는 관리자만. 예전에 회원이 쓴 공지도 관리자가 고치고 지운다
    @ParameterizedTest
    @ValueSource(strings = {"/community/notices/new", "/community/notices/1/edit"})
    void noticeWritePages_anonymous_redirectsToLogin(String path) throws Exception {
        mvc.perform(get(path).accept("text/html")).andExpect(redirectedUrlPattern("**/auth/login"));
    }

    @Test
    void noticeEditPost_anonymous_redirectsToLogin() throws Exception {
        mvc.perform(post("/community/notices/1/edit").accept("text/html")).andExpect(redirectedUrlPattern("**/auth/login"));
        verifyNoInteractions(eventService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/community/notices/new", "/community/notices/1/edit"})
    @WithMockUser(username = "bob", roles = "1")
    void noticeWritePages_member_403(String path) throws Exception {
        when(eventService.g_update(1)).thenReturn(postBy("bob")); // 본인이 예전에 쓴 공지라도
        mvc.perform(get(path)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/community/notices", "/community/notices/1/edit", "/community/notices/1/delete"})
    @WithMockUser(username = "bob", roles = "1")
    void noticeWrite_member_403_andNothingSaved(String path) throws Exception {
        mvc.perform(post(path).param("g_title", "t")).andExpect(status().isForbidden());
        verifyNoInteractions(eventService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/community/notices/new", "/community/notices/1/edit"})
    @WithMockUser(username = "boss", roles = "2")
    void noticeWritePages_admin_passesSecurity(String path) throws Exception {
        when(eventService.g_update(1)).thenReturn(postBy("bob")); // 회원이 예전에 쓴 공지도 관리자가 연다
        mvc.perform(get(path)).andExpect(passedSecurity()).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void noticeEditPage_missing_404() throws Exception {
        mvc.perform(get("/community/notices/9/edit")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void noticeEditPost_admin_updatesByPathNumber_notNewPost() throws Exception {
        when(eventService.g_update_resist(any())).thenReturn(1);

        mvc.perform(post("/community/notices/1/edit").param("g_number", "7").param("g_title", "새 제목").param("g_contents", "새 내용"))
                .andExpect(redirectedUrl("/community/notices/1"));

        ArgumentCaptor<EventVO> updated = ArgumentCaptor.forClass(EventVO.class);
        verify(eventService).g_update_resist(updated.capture());
        assertThat(updated.getValue().getG_number()).isEqualTo(1);
        assertThat(updated.getValue().getG_title()).isEqualTo("새 제목");
        verify(eventService, never()).gallery_g_board(any());
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void noticeEditPost_missing_404() throws Exception {
        mvc.perform(post("/community/notices/9/edit").param("g_title", "t")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void editPage_missingPost_404() throws Exception {
        mvc.perform(get("/community/free-posts/9/edit")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void freePostUpdate_othersPost_403() throws Exception {
        when(eventService.free_update_resist(any())).thenReturn(0); // 매퍼의 작성자 조건에 걸려 0건
        when(eventService.free_detail_update_select(1)).thenReturn(postBy("bob"));

        mvc.perform(post("/community/free-posts/1/edit").param("username", "bob").param("free_title", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void freePostUpdate_ownPost_updatesWithLoginUser() throws Exception {
        when(eventService.free_update_resist(any())).thenReturn(1);

        mvc.perform(post("/community/free-posts/1/edit").param("username", "bob").param("free_title", "x"))
                .andExpect(redirectedUrl("/community/free-posts/1"));

        ArgumentCaptor<EventVO> updated = ArgumentCaptor.forClass(EventVO.class);
        verify(eventService).free_update_resist(updated.capture());
        assertThat(updated.getValue().getUsername()).isEqualTo("alice");
        assertThat(updated.getValue().getFree_number()).isEqualTo(1);
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void freePostDelete_othersPost_403_andNothingDeleted() throws Exception {
        when(eventService.free_detail_update_select(1)).thenReturn(postBy("bob"));

        mvc.perform(post("/community/free-posts/1/delete")).andExpect(status().isForbidden());
        verify(eventService, never()).free_delete(anyInt(), any(), anyBoolean());
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void freePostDelete_admin_deletesOthersPost() throws Exception {
        when(eventService.free_detail_update_select(1)).thenReturn(postBy("bob"));
        when(eventService.free_delete(1, "boss", true)).thenReturn(true);

        mvc.perform(post("/community/free-posts/1/delete")).andExpect(redirectedUrl("/community/free-posts"));
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void freePostDelete_ownPost_deletes() throws Exception {
        when(eventService.free_detail_update_select(1)).thenReturn(postBy("alice"));
        when(eventService.free_delete(1, "alice", false)).thenReturn(true);

        mvc.perform(post("/community/free-posts/1/delete")).andExpect(redirectedUrl("/community/free-posts"));
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void noticeDelete_ownOldPost_member_403() throws Exception {
        when(eventService.g_update(1)).thenReturn(postBy("alice")); // 예전에 회원이 쓴 공지라도 회원은 못 지운다

        mvc.perform(post("/community/notices/1/delete")).andExpect(status().isForbidden());
        verify(eventService, never()).g_delete(anyInt(), any(), anyBoolean());
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void noticeDelete_missing_404() throws Exception {
        mvc.perform(post("/community/notices/9/delete")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void noticeDelete_admin_passesAdminFlag() throws Exception {
        when(eventService.g_delete(1, "boss", true)).thenReturn(1);

        mvc.perform(post("/community/notices/1/delete")).andExpect(redirectedUrl("/community/notices"));
    }

    // (f) 댓글 작성: 로그인 필수, 작성자는 요청 본문이 아니라 로그인 사용자
    @ParameterizedTest
    @ValueSource(strings = {"/api/free-posts/1/comments", "/api/notices/1/comments"})
    void commentPost_anonymous_401(String path) throws Exception {
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"hi\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(eventService);
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void freeComment_usernameFromLogin() throws Exception {
        when(eventService.Post_comment(any())).thenReturn(1);

        mvc.perform(post("/api/free-posts/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"hi\",\"username\":\"mallory\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<EventVO> saved = ArgumentCaptor.forClass(EventVO.class);
        verify(eventService).Post_comment(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("alice");
        assertThat(saved.getValue().getFree_number()).isEqualTo(1);
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void noticeComment_usernameFromLogin_clientNicknameIgnored() throws Exception {
        when(eventService.G_Comment(any())).thenReturn(1);

        mvc.perform(post("/api/notices/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"hi\",\"username\":\"mallory\",\"nickname\":\"운영자\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<G_CommentVO> saved = ArgumentCaptor.forClass(G_CommentVO.class);
        verify(eventService).G_Comment(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("alice");
        assertThat(saved.getValue().getNickname()).isNull(); // 매퍼가 회원 정보에서 채운다
    }

    // (f-2) 상점 목록 API가 JSON에 담는 HTML 조각(JS가 append)은 상품 이름·설명을 이스케이프한다
    @Test
    void snackStoreHtml_escapesNameAndDescription() throws Exception {
        com.example.movie.commandVO.MainsVO.DeliciousVO snack = new com.example.movie.commandVO.MainsVO.DeliciousVO();
        snack.setDelicious_name("<img src=x onerror=alert(1)>");
        snack.setResist_textarea("팝콘 & \"콜라\"");
        when(movieImageService.deliciousVO_two_list(any())).thenReturn(new java.util.ArrayList<>(java.util.List.of(snack)));

        String body = mvc.perform(get("/api/snacks").param("layout", "store"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        // 데이터 필드(delicious_name)는 원래 값 그대로, HTML 조각만 이스케이프된다
        String html = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).get(0).get("delicious_htmlContent").asText();

        assertThat(html).doesNotContain("<img").contains("&lt;img src=x onerror=alert(1)&gt;")
                .contains("팝콘 &amp; &quot;콜라&quot;");
    }

    // (g-1) 동시 로그인 1곳: 같은 사용자가 다른 곳에서 로그인하면 먼저 로그인한 세션이 만료된다.
    // 로그인마다 새 MyUserDetail 이 만들어지는 실제 흐름처럼 매번 새 객체를 돌려준다(equals/hashCode 가 username 기준이어야 묶인다)
    @Test
    void login_twice_firstSessionExpired() throws Exception {
        String encoded = new BCryptPasswordEncoder().encode("pw1");
        when(userDetailsService.loadUserByUsername("alice")).thenAnswer(inv -> {
            LoginVO member = new LoginVO();
            member.setUsername("alice");
            member.setPw(encoded);
            member.setRoles("ROLE_1");
            return new MyUserDetail(member);
        });

        MockHttpSession first = (MockHttpSession) mvc.perform(post("/auth/login").session(new MockHttpSession())
                        .param("username", "alice").param("pw", "pw1"))
                .andExpect(redirectedUrl("/")).andReturn().getRequest().getSession(false);
        MockHttpSession second = (MockHttpSession) mvc.perform(post("/auth/login").session(new MockHttpSession())
                        .param("username", "alice").param("pw", "pw1"))
                .andExpect(redirectedUrl("/")).andReturn().getRequest().getSession(false);

        assertThat(sessionRegistry.getSessionInformation(first.getId()).isExpired()).isTrue();
        assertThat(sessionRegistry.getSessionInformation(second.getId()).isExpired()).isFalse();
        // 먼저 로그인한 쪽의 다음 요청은 만료 처리 후 로그인 화면으로 보낸다(나중 쪽은 그대로 화면을 받는다)
        mvc.perform(get("/my-page").session(first)).andExpect(redirectedUrl("/auth/login"));
        assertThat(first.isInvalid()).isTrue();
        mvc.perform(get("/auth/login").session(second)).andExpect(status().isOk());
    }

    // (g-1b) 만료된 세션으로 API를 부르면 로그인 화면 리다이렉트(302) 대신 401
    @Test
    void expiredSession_api_401_page_redirect() throws Exception {
        String encoded = new BCryptPasswordEncoder().encode("pw1");
        when(userDetailsService.loadUserByUsername("alice")).thenAnswer(inv -> {
            LoginVO member = new LoginVO();
            member.setUsername("alice");
            member.setPw(encoded);
            member.setRoles("ROLE_1");
            return new MyUserDetail(member);
        });
        MockHttpSession first = (MockHttpSession) mvc.perform(post("/auth/login").session(new MockHttpSession())
                        .param("username", "alice").param("pw", "pw1"))
                .andReturn().getRequest().getSession(false);
        MockHttpSession firstAgain = (MockHttpSession) mvc.perform(post("/auth/login").session(new MockHttpSession())
                        .param("username", "alice").param("pw", "pw1"))
                .andReturn().getRequest().getSession(false);
        assertThat(sessionRegistry.getSessionInformation(first.getId()).isExpired()).isTrue();

        mvc.perform(get("/api/me").session(first))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
        assertThat(first.isInvalid()).isTrue();
        assertThat(firstAgain.isInvalid()).isFalse();
    }

    @Test
    void expiredSession_page_redirectsToLogin() throws Exception {
        String encoded = new BCryptPasswordEncoder().encode("pw1");
        when(userDetailsService.loadUserByUsername("bob")).thenAnswer(inv -> {
            LoginVO member = new LoginVO();
            member.setUsername("bob");
            member.setPw(encoded);
            member.setRoles("ROLE_1");
            return new MyUserDetail(member);
        });
        MockHttpSession first = (MockHttpSession) mvc.perform(post("/auth/login").session(new MockHttpSession())
                        .param("username", "bob").param("pw", "pw1"))
                .andReturn().getRequest().getSession(false);
        mvc.perform(post("/auth/login").session(new MockHttpSession()).param("username", "bob").param("pw", "pw1"));

        // 로그인 없이도 열리는 화면(permitAll)이어도 만료된 세션이면 로그인 화면으로 보낸다(기존 동작)
        mvc.perform(get("/community/free-posts").session(first)).andExpect(redirectedUrl("/auth/login"));
    }

    @Test
    void myUserDetail_sameUsername_equal() {
        UserDetails a = memberDetails("alice");
        assertThat(a).isEqualTo(memberDetails("alice")).hasSameHashCodeAs(memberDetails("alice"));
        assertThat(a).isNotEqualTo(memberDetails("bob"));
    }

    // (g) 로그인: 처리 경로는 POST /auth/login(필터) 하나, 인증 직후 세션 ID 가 바뀐다
    @Test
    void login_changesSessionId_andFillsSessionValues() throws Exception {
        givenMember("alice", "pw1");
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();

        MvcResult result = mvc.perform(post("/auth/login").session(session)
                        .param("username", "alice").param("pw", "pw1"))
                .andExpect(redirectedUrl("/"))
                .andReturn();

        HttpSession after = result.getRequest().getSession(false);
        assertThat(after.getId()).isNotEqualTo(before); // 세션 고정 방지
        assertThat(after.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNotNull();
        // 화면 컨트롤러(예: ReservationController)가 읽는 세션 값도 채워진다
        assertThat(after.getAttribute("user")).isInstanceOf(UserDetails.class);
        assertThat(after.getAttribute("roles")).isEqualTo("ROLE_1");
    }

    @Test
    void login_wrongPassword_backToLogin_notAuthenticated() throws Exception {
        givenMember("alice", "pw1");

        MvcResult result = mvc.perform(post("/auth/login").param("username", "alice").param("pw", "nope"))
                .andExpect(redirectedUrl("/auth/login"))
                .andReturn();

        HttpSession session = result.getRequest().getSession(false);
        assertThat(session == null ? null : session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
    }

    @Test
    void login_oldFormPath_isGone() throws Exception {
        givenMember("alice", "pw1");

        MvcResult result = mvc.perform(post("/auth/login/form").param("username", "alice").param("password", "pw1"))
                .andExpect(status().isNotFound())
                .andReturn();

        verify(userDetailsService, never()).loadUserByUsername(anyString());
        HttpSession session = result.getRequest().getSession(false);
        assertThat(session == null ? null : session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
    }

    @Test
    void loginPage_get_stillServedByController() throws Exception {
        mvc.perform(get("/auth/login")).andExpect(status().isOk()).andExpect(view().name("movie/login/login"));
    }

    // (h) 이미지 등록·제공: 저장 이름은 서버가 정하고, 주소의 경로 조각에 '..' 가 있으면 400
    @Test
    @WithMockUser(roles = "2")
    void movieUpload_clientFilenameIgnored_savedAsUuidInsideRoot() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "../../escape.png", "image/png", new byte[]{1, 2, 3});

        mvc.perform(multipart("/api/movies").file(file).param("movie_title", "t").param("movie_textarea", "x")
                        .param("movie_filename", "../../escape.png").param("uploadPaths", "x"))
                .andExpect(status().isOk());

        ArgumentCaptor<MovieVO> saved = ArgumentCaptor.forClass(MovieVO.class);
        verify(movieImageService).movie_resist(saved.capture());
        String storedName = saved.getValue().getMovie_filename();
        assertThat(storedName).matches("[0-9a-f-]{36}\\.png");
        Path stored = Paths.get("build/test-upload", saved.getValue().getFilePath(), storedName);
        assertThat(Files.exists(stored)).isTrue();
        Files.deleteIfExists(stored);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/movies", "/api/events", "/api/gift-cards"})
    @WithMockUser(roles = "2")
    void upload_disallowedExtension_400_andNothingSaved(String path) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "shell.jsp", "image/png", new byte[]{1});

        mvc.perform(multipart(path).file(file)
                        .param("movie_title", "t").param("movie_textarea", "x").param("movie_filename", "shell.jsp")
                        .param("event_name", "e").param("resist_textarea", "x")
                        .param("Gifticon_name", "g").param("Gifticon_filename", "shell.jsp")
                        .param("uploadPaths", "x"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(movieImageService);
    }

    @Test
    @WithMockUser(roles = "2")
    void snackAndTicketUpload_disallowedExtension_400() throws Exception {
        mvc.perform(multipart("/api/snacks").file(new MockMultipartFile("delicious_file", "a.html", "text/html", new byte[]{1}))
                        .param("delicious_name", "n").param("delicious_filename", "a.html")
                        .param("resist_textarea", "x").param("uploadPaths", "x"))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/movie-tickets").file(new MockMultipartFile("movie_ticket_file", "a.html", "text/html", new byte[]{1}))
                        .param("movie_ticket_name", "n").param("movie_ticket_filename", "a.html")
                        .param("resist_textarea", "x").param("uploadPaths", "x"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(movieImageService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/images/movies/20261201/...", "/images/snacks/.../a.png",
            "/images/events/20261201/C:b.jpg", "/images/gift-cards/x:y/a.png", "/images/movie-tickets/20261201/...."})
    void imageServe_dotOnlyOrDriveSegment_400(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isBadRequest());
    }

    // (i) 문의: 1:1 비공개. 상세·댓글·조회수는 작성자 본인 또는 관리자만, 목록은 본인 것만(관리자는 전체)
    @Test
    @WithMockUser(username = "alice", roles = "1")
    void inquiryDetail_othersInquiry_403() throws Exception {
        when(chatService.Question_detail(1)).thenReturn(inquiryBy("bob"));

        mvc.perform(get("/inquiries/1").sessionAttr("user", memberDetails("alice"))).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void inquiryDetail_missing_404() throws Exception {
        mvc.perform(get("/inquiries/9").sessionAttr("user", memberDetails("alice"))).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/inquiries/1/comments", "/api/inquiries/1/views"})
    @WithMockUser(username = "alice", roles = "1")
    void inquiryApi_othersInquiry_403(String path) throws Exception {
        when(chatService.findQuestionOwner(1)).thenReturn("bob");

        mvc.perform(get(path)).andExpect(status().is(path.endsWith("views") ? 405 : 403));
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"hi\"}"))
                .andExpect(status().isForbidden());
        verify(chatService, never()).question_comment(anyInt());
        verify(chatService, never()).Question_comment_resist(any());
        verify(chatService, never()).Q_count(anyInt());
    }

    @Test
    void inquiryApi_anonymous_401() throws Exception {
        mvc.perform(get("/api/inquiries/1/comments")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/inquiries/1/views")).andExpect(status().isUnauthorized());
        verifyNoInteractions(chatService);
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void inquiryApi_missing_404() throws Exception {
        mvc.perform(get("/api/inquiries/9/comments")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void inquiryComments_owner_ok() throws Exception {
        when(chatService.findQuestionOwner(1)).thenReturn("alice");

        mvc.perform(get("/api/inquiries/1/comments")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void inquiryComments_admin_canReadAndAnswerOthers() throws Exception {
        when(chatService.findQuestionOwner(1)).thenReturn("alice");
        when(chatService.Question_comment_resist(any())).thenReturn(1);

        mvc.perform(get("/api/inquiries/1/comments")).andExpect(status().isOk());
        mvc.perform(post("/api/inquiries/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"답변\",\"username\":\"alice\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Q_CommentVO> saved = ArgumentCaptor.forClass(Q_CommentVO.class);
        verify(chatService).Question_comment_resist(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("boss");
        assertThat(saved.getValue().getNickname()).isNull();
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void inquiryList_memberSeesOwnOnly() throws Exception {
        mvc.perform(get("/inquiries").sessionAttr("user", memberDetails("alice")));

        verify(chatService).Question_show(any(Criteria.class), eq("alice"), eq(false));
        verify(chatService).Question_total(any(Criteria.class), eq("alice"), eq(false));
    }

    @Test
    @WithMockUser(username = "boss", roles = "2")
    void inquiryList_adminSeesAll() throws Exception {
        mvc.perform(get("/inquiries").sessionAttr("user", memberDetails("boss")));

        verify(chatService).Question_show(any(Criteria.class), eq("boss"), eq(true));
    }

    @Test
    @WithMockUser(username = "alice", roles = "1")
    void inquiryCreate_authorIsLoginUser() throws Exception {
        when(chatService.Question_writer(any())).thenReturn(1);

        mvc.perform(post("/inquiries").param("username", "mallory").param("Q_title", "t"))
                .andExpect(redirectedUrl("/inquiries"));

        ArgumentCaptor<ChatVO> saved = ArgumentCaptor.forClass(ChatVO.class);
        verify(chatService).Question_writer(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("alice");
    }

    private static ChatVO inquiryBy(String username) {
        ChatVO vo = new ChatVO();
        vo.setUsername(username);
        vo.setQ_number(1);
        return vo;
    }

    private static UserDetails memberDetails(String username) {
        LoginVO vo = new LoginVO();
        vo.setUsername(username);
        vo.setRoles("ROLE_1");
        return new MyUserDetail(vo);
    }

    private void givenMember(String username, String rawPassword) {
        LoginVO member = new LoginVO();
        member.setUsername(username);
        member.setPw(new BCryptPasswordEncoder().encode(rawPassword));
        member.setRoles("ROLE_1");
        when(userDetailsService.loadUserByUsername(username)).thenReturn(new MyUserDetail(member));
    }

    private static EventVO postBy(String username) {
        EventVO vo = new EventVO();
        vo.setUsername(username);
        vo.setFree_number(1);
        vo.setG_number(1);
        return vo;
    }
}
