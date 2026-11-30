package com.example.movie.SecuritySet;


import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.server.Session;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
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
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.LinkedHashMap;

@Configuration //설정파일임
@EnableWebSecurity
public class MovieConfig implements WebMvcConfigurer {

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
                .mvcMatchers("/community/free-posts/new", "/community/notices/new").hasAnyRole("1", "2")
                // 글 등록·수정·삭제와 댓글 작성은 로그인 필수. 작성자 확인(남의 글 403)은 컨트롤러·매퍼가 한다
                .mvcMatchers(HttpMethod.POST, "/community/free-posts", "/community/notices",
                        "/community/free-posts/{freeNumber}/edit", "/community/free-posts/{freeNumber}/delete",
                        "/community/notices/{gNumber}/delete",
                        "/api/free-posts/{freeNumber}/comments", "/api/notices/{gNumber}/comments").hasAnyRole("1", "2")
                .mvcMatchers("/community/free-posts/{freeNumber}/edit", "/community/notices/{gNumber}/edit").hasAnyRole("1", "2")
                .mvcMatchers("/reservations/**").hasAnyRole("1", "2")
                .mvcMatchers("/inquiries/**", "/api/inquiries/**").hasAnyRole("1", "2")
                .anyRequest().permitAll());

        // 로그인이 필요할 때: API(/api/**)는 302 대신 401(fetch·ajax가 로그인 HTML을 받지 않게), 그 밖은 로그인 화면으로.
        // defaultAuthenticationEntryPointFor 만 쓰면 Accept 헤더가 HTML이 아닌 화면 요청까지 401이 되어 진입점을 직접 정한다.
        // 권한 부족(로그인했지만 관리자가 아님)은 기본 403.
        LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> entryPoints = new LinkedHashMap<>();
        entryPoints.put(new AntPathRequestMatcher("/api/**"), new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED));
        DelegatingAuthenticationEntryPoint entryPoint = new DelegatingAuthenticationEntryPoint(entryPoints);
        entryPoint.setDefaultEntryPoint(new LoginUrlAuthenticationEntryPoint("/auth/login"));
        http.exceptionHandling().authenticationEntryPoint(entryPoint);


        //시큐러티 기반의 플로그인을 사용한다.
        http.formLogin()
                .loginPage("/auth/login") // 커스터마이징된 로그인 페이지 경로
                // 로그인 처리는 LoginController(POST /auth/login)가 한다. 이 필터 경로를 /auth/login 과 같게 두면
                // 필터가 먼저 가로채 password 파라미터(폼은 pw)를 찾다가 항상 실패하므로 쓰이지 않는 다른 경로로 둔다
                .loginProcessingUrl("/auth/login/form")
////                .usernameParameter("yyy") // 사용자명 파라미터 이름 설정
////                .passwordParameter("xxx"); //패스워드 파라미터 변경 시에 씋수있고
                .defaultSuccessUrl("/")
                .failureUrl("/auth/login")
                .failureForwardUrl("/auth/login");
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
                        response.sendRedirect("/auth/login");
                    }
                });
        return http.build();
    }

        @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }
//    @Bean
//    public HttpSessionEventPublisher httpSessionEventPublisher() {
//        return new HttpSessionEventPublisher();
//    }

    @Bean
    public AuthenticationManager authManager(HttpSecurity http) throws Exception {
        AuthenticationManagerBuilder authenticationManagerBuilder =
                http.getSharedObject(AuthenticationManagerBuilder.class);
        // 사용자 세부 정보 서비스 설정 (예: userDetailService)
        return authenticationManagerBuilder.build();
    }
}
