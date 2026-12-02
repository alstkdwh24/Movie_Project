package com.example.movie;

import com.example.movie.LoginService.LoginService;
import com.example.movie.LoginService.SocialLoginService;
import com.example.movie.SecuritySet.MovieConfig;
import com.example.movie.commandVO.LoginVO;
import com.example.movie.controller.KakaoLoginController;
import com.example.movie.controller.LoginController;
import com.example.movie.controller.NaverLoginController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

/** 가입 아이디 제한과 카카오·네이버 로그인 진입·콜백 거부. 외부 API는 부르지 않는다. */
@WebMvcTest(controllers = {LoginController.class, KakaoLoginController.class, NaverLoginController.class})
@Import(MovieConfig.class)
@TestPropertySource(properties = {
        "project.upload.path=build/test-upload",
        "spring.login.KAKAO_CLIENT_ID=test-kakao",
        "spring.login.KAKAO_REDIRECT_URI=http://localhost/auth/kakao/callback",
        "spring.login.NAVER_CLIENT_ID=",
        "spring.login.NAVER_CLIENT_SECRET=",
        "spring.login.NAVER_REDIRECT_URI="})
class SocialLoginWebTest {

    @Autowired
    MockMvc mvc;

    @MockBean(name = "loginService")
    LoginService loginService;
    @MockBean
    SocialLoginService socialLoginService;
    @MockBean
    UserDetailsService userDetailsService;
    @MockBean
    JpaMetamodelMappingContext jpaMetamodelMappingContext; // @EnableJpaAuditing 때문에 필요

    @ParameterizedTest
    @ValueSource(strings = {"kakao_1", "naver_abc", "KAKAO_1", "kākao1", "ab", "has space", "under_score", "a2345678901234567890x", "아이디테스트"})
    void signup_disallowedUsername_rejected(String username) throws Exception {
        mvc.perform(post("/auth/signup").param("username", username).param("pw", "pw1234"))
                .andExpect(redirectedUrl("/auth/signup"))
                .andExpect(flash().attribute("msg", "사용할 수 없는 아이디입니다. 영문·숫자 4~20자로 입력해 주세요."));
        verify(loginService, never()).Login_join(any());
    }

    @Test
    void signup_normalUsername_joins() throws Exception {
        when(loginService.Login_join(any(LoginVO.class))).thenReturn(1);

        mvc.perform(post("/auth/signup").param("username", "movieFan01").param("pw", "pw1234"))
                .andExpect(redirectedUrl("/"));
        verify(loginService).Login_join(any(LoginVO.class));
    }

    @Test
    void kakao_start_redirectsToKakaoWithStateInSession() throws Exception {
        MockHttpSession session = new MockHttpSession();

        String location = mvc.perform(get("/auth/kakao").session(session))
                .andReturn().getResponse().getRedirectedUrl();
        Object state = session.getAttribute("kakaoOAuthState");
        assertThat(state).isNotNull();
        assertThat(location).startsWith("https://kauth.kakao.com/oauth/authorize?")
                .contains("client_id=test-kakao", "state=" + state);
    }

    @Test
    void naver_notConfigured_backToLoginWithMessage() throws Exception {
        mvc.perform(get("/auth/naver"))
                .andExpect(redirectedUrl("/auth/login"))
                .andExpect(flash().attribute("msg", "네이버 로그인이 아직 설정되지 않았습니다."));
    }

    @Test
    void kakao_callback_stateMismatch_rejectedWithoutLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("kakaoOAuthState", "expected");

        mvc.perform(get("/auth/kakao/callback").param("code", "c").param("state", "forged").session(session))
                .andExpect(redirectedUrl("/auth/login"))
                .andExpect(flash().attribute("msg", "카카오 로그인에 실패했습니다."));
        verifyNoInteractions(socialLoginService);
    }

    @Test
    void kakao_callback_noSavedState_rejectedWithoutLogin() throws Exception {
        mvc.perform(get("/auth/kakao/callback").param("code", "c").param("state", "any"))
                .andExpect(redirectedUrl("/auth/login"));
        verifyNoInteractions(socialLoginService);
    }

    @Test
    void naver_callback_stateMismatch_rejectedWithoutLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("naverOAuthState", "expected");

        mvc.perform(get("/auth/naver/callback").param("code", "c").param("state", "forged").session(session))
                .andExpect(redirectedUrl("/auth/login"))
                .andExpect(flash().attribute("msg", "네이버 로그인에 실패했습니다."));
        assertThat(session.getAttribute("naverOAuthState")).isNull(); // 한 번 쓴 state는 지운다
        verifyNoInteractions(socialLoginService);
    }
}
