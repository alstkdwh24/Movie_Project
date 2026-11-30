package com.example.movie;

import com.example.movie.LoginService.LoginService;
import com.example.movie.RestController.ApiRestController;
import com.example.movie.RestController.Delicious_resist_RestController;
import com.example.movie.RestController.Event_Resist_RestController;
import com.example.movie.RestController.Movie_Resist_RestController;
import com.example.movie.RestController.Movie_gifticon_RestController;
import com.example.movie.RestController.Movie_ticket_resist_RestController;
import com.example.movie.SecuritySet.MovieConfig;
import com.example.movie.communityEventService.EventService;
import com.example.movie.controller.EventController;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * MovieConfig 접근 규칙. application.properties 없이 MVC·보안 계층만 띄운다(서비스는 목).
 * ROLE_1=일반 회원, ROLE_2=관리자.
 */
@WebMvcTest(controllers = {
        Movie_Resist_RestController.class, Delicious_resist_RestController.class, Event_Resist_RestController.class,
        Movie_gifticon_RestController.class, Movie_ticket_resist_RestController.class,
        EventController.class, ApiRestController.class})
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
    @MockBean
    UserDetailsService userDetailsService;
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
}
