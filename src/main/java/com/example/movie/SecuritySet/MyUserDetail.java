    package com.example.movie.SecuritySet;

    import com.example.movie.commandVO.LoginVO;
    import org.springframework.beans.factory.annotation.Autowired;
    import org.springframework.security.core.GrantedAuthority;
    import org.springframework.security.core.userdetails.UserDetails;

    import java.util.ArrayList;
    import java.util.Collection;
    import java.util.List;
    import java.util.Objects;

    public class MyUserDetail implements UserDetails {


        private final LoginVO VO;

        public MyUserDetail(LoginVO vo) {
            this.VO = vo;
        }
        public String getrole(){
            return VO.getRoles();
        }
        @Override
        public Collection<? extends GrantedAuthority> getAuthorities() {
            List<GrantedAuthority> list= new ArrayList<>();
            list.add(new GrantedAuthority() {
                @Override
                public String getAuthority() {
                    return VO.getRoles();
                }
            });

            return list;
        }

        @Override
        public String getPassword() {

            return VO.getPw(); // 암호화된 비밀번호 반환
        }

        @Override
        public String getUsername() {
            return VO.getUsername();
        }

        @Override
        public boolean isAccountNonExpired() {
            return true;
        }

        @Override
        public boolean isAccountNonLocked() {
            return true;
        }

        @Override
        public boolean isCredentialsNonExpired() {
            return true;
        }

        @Override
        public boolean isEnabled() {
            return true;
        }

        // SessionRegistry 가 principal 을 Map 키로 써서 같은 사용자의 세션을 모은다.
        // 로그인마다 새 객체가 만들어지므로 username 으로 같다고 봐야 maximumSessions(1) 이 동작한다.
        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof MyUserDetail)) {
                return false;
            }
            return Objects.equals(getUsername(), ((MyUserDetail) o).getUsername());
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(getUsername());
        }
    }
