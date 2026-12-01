package com.example.movie.SecuritySet;


import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.server.CookieSameSiteSupplier;
import org.springframework.boot.web.servlet.server.Session;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.session.SessionInformationExpiredEvent;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.support.SessionFlashMapManager;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.LinkedHashMap;

@Configuration //설정파일임
@EnableWebSecurity
public class MovieConfig implements WebMvcConfigurer {

    // fetch·ajax로 부르는 API. 로그인이 필요하거나 세션이 만료되면 리다이렉트 대신 401로 답한다
    private static final RequestMatcher API_PATHS = new AntPathRequestMatcher("/api/**");

    //    @Autowired{
//    @Autowired
//    private MyUserDetailService userDetailService;


    @Override
    public void addCorsMappings(CorsRegistry registry){
        registry.addMapping("/**")
                .allowedOrigins("http://15.164.7.12:9494")
                .allowedMethods("GET", "POST", "PUT", "DELETE")
                .allowCredentials(true);
    }
    @Bean
    public BCryptPasswordEncoder encoder() {
        return new BCryptPasswordEncoder();
    }
//public BCryptPasswordEncoder passwordEncoder() {
//    return new BCryptPasswordEncoder();
//}

    @Bean
    public SecurityFilterChain SecurityFilterChain(HttpSecurity http) throws Exception {
        http.csrf().disable().cors();
        // ROLE_1=일반 회원, ROLE_2=관리자. /api/me·/api/reservations·/api/payments 는 컨트롤러가 Principal로 401을 돌려준다.
        // /payment/webhook 은 포트원이 부르는 공개 주소라 permitAll 로 둔다(서명 검증은 컨트롤러).
        http.authorizeRequests((authorize) -> authorize
                // mvcMatchers: Spring MVC와 같은 규칙으로 경로를 맞춘다. antMatchers 는 끝 슬래시(/api/movies/)를 다른 경로로 보는데
                // MVC 는 같은 핸들러로 보내므로, 규칙을 비껴 permitAll 로 컨트롤러에 닿는 틈이 생긴다.
                .mvcMatchers("/my-page/**").hasAnyRole("1", "2")
                .mvcMatchers("/admin/**").hasRole("2")
                .mvcMatchers(HttpMethod.POST, "/api/movies", "/api/snacks", "/api/events", "/api/gift-cards", "/api/movie-tickets").hasRole("2")
                // 그 글의 댓글을 모두 지우는 API(작성자 검사 없음)라 관리자만
                .mvcMatchers(HttpMethod.DELETE, "/api/free-posts/{freeNumber}/comments").hasRole("2")
                // 공지사항은 관리자만 쓰고 고치고 지운다(등록·수정 화면 포함). 아래 회원 규칙보다 먼저 둔다
                .mvcMatchers("/community/notices/new", "/community/notices/{gNumber}/edit").hasRole("2")
                .mvcMatchers(HttpMethod.POST, "/community/notices", "/community/notices/{gNumber}/delete").hasRole("2")
                .mvcMatchers("/community/free-posts/new").hasAnyRole("1", "2")
                // 글 등록·수정·삭제와 댓글 작성은 로그인 필수. 작성자 확인(남의 글 403)은 컨트롤러·매퍼가 한다
                .mvcMatchers(HttpMethod.POST, "/community/free-posts",
                        "/community/free-posts/{freeNumber}/edit", "/community/free-posts/{freeNumber}/delete",
                        "/api/free-posts/{freeNumber}/comments", "/api/notices/{gNumber}/comments").hasAnyRole("1", "2")
                .mvcMatchers("/community/free-posts/{freeNumber}/edit").hasAnyRole("1", "2")
                .mvcMatchers("/reservations/**").hasAnyRole("1", "2")
                .mvcMatchers("/inquiries/**", "/api/inquiries/**").hasAnyRole("1", "2")
                .anyRequest().permitAll());

        // 로그인이 필요할 때: API(/api/**)는 302 대신 401(fetch·ajax가 로그인 HTML을 받지 않게), 그 밖은 로그인 화면으로.
        // defaultAuthenticationEntryPointFor 만 쓰면 Accept 헤더가 HTML이 아닌 화면 요청까지 401이 되어 진입점을 직접 정한다.
        // 권한 부족(로그인했지만 관리자가 아님)은 기본 403.
        LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> entryPoints = new LinkedHashMap<>();
        entryPoints.put(API_PATHS, new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED));
        DelegatingAuthenticationEntryPoint entryPoint = new DelegatingAuthenticationEntryPoint(entryPoints);
        entryPoint.setDefaultEntryPoint(new LoginUrlAuthenticationEntryPoint("/auth/login"));
        http.exceptionHandling().authenticationEntryPoint(entryPoint);


        //시큐러티 기반의 플로그인을 사용한다.
        // 로그인은 이 필터 한 곳에서만 처리한다(예전 LoginController POST /auth/login 과 /auth/login/form 이 둘 다 살아 있어
        // 필터 쪽으로 로그인하면 세션 "user" 가 비어 화면에서 NPE 가 났다). 필터를 쓰면 인증 직후 세션 ID 가 바뀌고
        // (세션 고정 방지, 기본 changeSessionId) maximumSessions 도 적용된다.
        http.formLogin()
                .loginPage("/auth/login") // GET 은 LoginController 가 화면을 보여 주고, POST 는 이 필터가 처리
                .loginProcessingUrl("/auth/login")
                .usernameParameter("username")
                .passwordParameter("pw") // login.html 폼의 비밀번호 필드 이름
                .successHandler((request, response, authentication) -> {
                    // 화면 컨트롤러들이 읽는 세션 값(예전 컨트롤러 로그인과 같은 이름)
                    HttpSession session = request.getSession();
                    session.setAttribute("user", authentication.getPrincipal());
                    session.setAttribute("roles", authentication.getAuthorities().stream()
                            .map(GrantedAuthority::getAuthority).findFirst().orElse(null));
                    session.setMaxInactiveInterval(2000);
                    redirectWithMessage(request, response, "/", "정상적으로 로그인되었습니다");
                })
                .failureHandler((request, response, exception) ->
                        redirectWithMessage(request, response, "/auth/login", "로그인에 실패했습니다."));
        http.logout()
                // csrf 가 꺼져 있으면 logoutUrl 은 GET 도 받으므로 POST 만 받도록 직접 지정
                .logoutRequestMatcher(new AntPathRequestMatcher("/auth/logout", "POST"))
                .logoutSuccessUrl("/auth/login")
                .addLogoutHandler((request, response, authentication) -> {
                    HttpSession session = request.getSession();
                    if (session != null) {
                        session.invalidate();



                    }


                })
                .logoutSuccessHandler((request, response, authentication) -> {
                    response.sendRedirect("/auth/login");
                });


                http.sessionManagement()
                .maximumSessions(1)
                .sessionRegistry(sessionRegistry())
                .expiredSessionStrategy(new SessionInformationExpiredStrategy() {
                    @Override
                    public void onExpiredSessionDetected(SessionInformationExpiredEvent event) throws IOException, ServletException {
                        HttpServletResponse response = event.getResponse();
                        // API는 로그인 화면 HTML(302) 대신 401. 위 인증 진입점과 같은 /api/** 기준
                        if (API_PATHS.matches(event.getRequest())) {
                            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                            return;
                        }
                        response.sendRedirect("/auth/login");
                    }
                });
        return http.build();
    }

        @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }
    // 세션 생성·만료·ID 변경을 SessionRegistry 에 알린다. 없으면 만료된 세션이 레지스트리에 남는다
    // (스프링 부트가 HttpSessionListener 빈을 서블릿 리스너로 등록한다)
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    // CSRF를 꺼 두었으므로(기존 설정) 세션 쿠키를 SameSite=Lax로 보내 다른 사이트의 POST(예: 결제 취소)에 쿠키가 붙지 않게 한다.
    // 브라우저 기본값에 기대지 않으려고 서버에서 명시한다
    @Bean
    public CookieSameSiteSupplier sessionCookieSameSite() {
        return CookieSameSiteSupplier.ofLax().whenHasName("JSESSIONID");
    }

    /** 필터에서 리다이렉트할 때도 컨트롤러의 addFlashAttribute("msg") 처럼 다음 화면에 한 번만 메시지를 보인다 */
    private static void redirectWithMessage(HttpServletRequest request, HttpServletResponse response,
                                            String target, String message) throws IOException {
        FlashMap flashMap = new FlashMap();
        flashMap.put("msg", message);
        flashMap.setTargetRequestPath(target);
        new SessionFlashMapManager().saveOutputFlashMap(flashMap, request, response);
        response.sendRedirect(request.getContextPath() + target);
    }
}
