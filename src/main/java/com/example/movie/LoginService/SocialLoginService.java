package com.example.movie.LoginService;

import com.example.movie.commandVO.LoginVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.ConcurrentSessionControlAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

/**
 * 카카오·네이버 로그인이 함께 쓰는 회원 연결과 로그인 처리.
 * 로그인 결과는 폼 로그인(MovieConfig successHandler)과 같게 맞춘다: SecurityContext, 세션 "user"·"roles".
 */
@Slf4j
@Service
public class SocialLoginService {

    public static final String KAKAO_PREFIX = "kakao_";
    public static final String NAVER_PREFIX = "naver_";
    private static final int NICKNAME_MAX = 100; // members.nickname VARCHAR(100)

    private final LoginService loginService;
    private final UserDetailsService userDetailsService;
    private final SessionAuthenticationStrategy sessionStrategy;

    public SocialLoginService(@Qualifier("loginService") LoginService loginService,
                              UserDetailsService userDetailsService,
                              SessionRegistry sessionRegistry) {
        this.loginService = loginService;
        this.userDetailsService = userDetailsService;
        // 폼 로그인이 쓰는 세션 처리와 같게: 동시 로그인 1개 제한(MovieConfig maximumSessions(1)), 세션 ID 교체(세션 고정 방지), 레지스트리 등록
        ConcurrentSessionControlAuthenticationStrategy concurrent = new ConcurrentSessionControlAuthenticationStrategy(sessionRegistry);
        concurrent.setMaximumSessions(1);
        this.sessionStrategy = new CompositeSessionAuthenticationStrategy(Arrays.asList(
                concurrent,
                new ChangeSessionIdAuthenticationStrategy(),
                new RegisterSessionAuthenticationStrategy(sessionRegistry)));
    }

    /** 일반 가입에서 쓸 수 없는 아이디인지(소셜 로그인 전용 접두사). 대소문자는 무시한다. */
    public static boolean isReservedUsername(String username) {
        if (username == null) {
            return true;
        }
        String lower = username.toLowerCase(Locale.ROOT);
        return lower.startsWith(KAKAO_PREFIX) || lower.startsWith(NAVER_PREFIX);
    }

    /** 접두사+소셜 회원번호로 members를 찾고, 없으면 새로 가입시킨다. */
    public LoginVO findOrJoin(String prefix, String socialId, String nickname) {
        String username = prefix + socialId;

        LoginVO member = loginService.login(username);
        if (member != null) {
            return member;
        }

        // 일반 로그인 폼으로는 들어올 수 없도록 아무도 모르는 무작위 비밀번호를 넣는다(Login_join이 BCrypt로 암호화하고 roles는 ROLE_1로 고정).
        LoginVO newMember = LoginVO.builder()
                .username(username)
                .nickname(trimNickname(nickname))
                .pw(UUID.randomUUID().toString())
                .build();
        try {
            loginService.Login_join(newMember);
        } catch (DuplicateKeyException e) {
            // 같은 계정의 콜백이 동시에 들어와 이미 가입된 경우: 다시 조회해서 쓴다.
            log.info("소셜 회원이 이미 가입되어 있어 기존 계정을 사용합니다({}).", prefix);
        }

        member = loginService.login(username);
        if (member == null) {
            throw new IllegalStateException("소셜 회원 가입 후 조회에 실패했습니다(" + prefix + ").");
        }
        return member;
    }

    /** 비밀번호 대신 소셜 인증을 거쳤으므로 AuthenticationManager는 쓰지 않는다. */
    public void signIn(HttpServletRequest request, HttpServletResponse response, LoginVO member) {
        UserDetails userDetails = userDetailsService.loadUserByUsername(member.getUsername());
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

        request.getSession(); // 세션 ID 교체 전략은 세션이 있어야 동작한다
        sessionStrategy.onAuthentication(authentication, request, response);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        HttpSession session = request.getSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        session.setAttribute("user", userDetails);
        session.setAttribute("roles", authentication.getAuthorities().stream()
                .map(a -> a.getAuthority()).findFirst().orElse(null));
        session.setMaxInactiveInterval(2000);
    }

    private String trimNickname(String nickname) {
        if (nickname == null || nickname.isEmpty()) {
            return null;
        }
        return nickname.length() > NICKNAME_MAX ? nickname.substring(0, NICKNAME_MAX) : nickname;
    }
}
