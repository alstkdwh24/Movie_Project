package com.example.movie;

import com.example.movie.LoginService.LoginService;
import com.example.movie.LoginService.SocialLoginService;
import com.example.movie.SecuritySet.MyUserDetail;
import com.example.movie.commandVO.LoginVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocialLoginServiceTest {

    private final LoginService loginService = mock(LoginService.class);
    private final UserDetailsService userDetailsService = mock(UserDetailsService.class);
    private final SessionRegistryImpl sessionRegistry = new SessionRegistryImpl();
    private final SocialLoginService service = new SocialLoginService(loginService, userDetailsService, sessionRegistry);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static LoginVO member(String username) {
        return LoginVO.builder().username(username).pw("x").roles("ROLE_1").build();
    }

    @Test
    void 이미_가입된_소셜_회원은_가입하지_않고_그대로_쓴다() {
        when(loginService.login("kakao_7")).thenReturn(member("kakao_7"));

        assertThat(service.findOrJoin(SocialLoginService.KAKAO_PREFIX, "7", "닉").getUsername()).isEqualTo("kakao_7");
        verify(loginService, never()).Login_join(any());
    }

    @Test
    void 처음이면_접두사_아이디와_무작위_비밀번호로_가입한다() {
        when(loginService.login("naver_abc")).thenReturn(null, member("naver_abc"));
        ArgumentCaptor<LoginVO> joined = ArgumentCaptor.forClass(LoginVO.class);

        service.findOrJoin(SocialLoginService.NAVER_PREFIX, "abc", "n".repeat(150));

        verify(loginService).Login_join(joined.capture());
        assertThat(joined.getValue().getUsername()).isEqualTo("naver_abc");
        assertThat(joined.getValue().getPw()).hasSize(36); // UUID, Login_join이 BCrypt로 암호화
        assertThat(joined.getValue().getNickname()).hasSize(100);
    }

    @Test
    void 동시_가입으로_중복키가_나면_다시_조회해서_쓴다() {
        when(loginService.login("kakao_9")).thenReturn(null, member("kakao_9"));
        when(loginService.Login_join(any())).thenThrow(new DuplicateKeyException("dup"));

        assertThat(service.findOrJoin(SocialLoginService.KAKAO_PREFIX, "9", null).getUsername()).isEqualTo("kakao_9");
    }

    @Test
    void 소셜_로그인은_세션ID를_바꾸고_폼로그인과_같은_세션값을_남긴다() {
        MyUserDetail details = new MyUserDetail(member("kakao_7"));
        when(userDetailsService.loadUserByUsername("kakao_7")).thenReturn(details);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);
        String before = session.getId();

        service.signIn(request, new MockHttpServletResponse(), member("kakao_7"));

        MockHttpSession after = (MockHttpSession) request.getSession();
        assertThat(after.getId()).isNotEqualTo(before);
        assertThat(after.getAttribute("user")).isSameAs(details);
        assertThat(after.getAttribute("roles")).isEqualTo("ROLE_1");
        SecurityContext saved = (SecurityContext) after.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(saved.getAuthentication().getPrincipal()).isSameAs(details);
        assertThat(sessionRegistry.getAllSessions(details, false)).hasSize(1);
    }

    @Test
    void 소셜_전용_접두사는_대소문자_무시하고_예약된다() {
        assertThat(SocialLoginService.isReservedUsername("Kakao_1")).isTrue();
        assertThat(SocialLoginService.isReservedUsername("NAVER_x")).isTrue();
        assertThat(SocialLoginService.isReservedUsername("movieFan")).isFalse();
        assertThat(SocialLoginService.isReservedUsername(null)).isTrue();
    }
}
