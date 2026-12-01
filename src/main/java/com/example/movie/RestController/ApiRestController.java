package com.example.movie.RestController;

import com.example.movie.LoginService.LoginService;
import com.example.movie.commandVO.LoginUpdateVO;
import com.example.movie.commandVO.LoginVO;
import com.example.movie.commandVO.MyAccountResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/** 내 회원 정보. 예전에는 username 파라미터로 아무나 남의 정보를 보고 고칠 수 있었고 pw 해시도 응답에 실렸다 */
@RestController
@RequestMapping("/api/me")
public class ApiRestController {

    @Autowired
    @Qualifier("loginService")
    private LoginService loginService;

    @GetMapping
    public ResponseEntity<MyAccountResponse> getMyAccount(Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        LoginVO vo = loginService.login(principal.getName());
        if (vo == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(MyAccountResponse.from(vo));
    }

    @PutMapping
    public ResponseEntity<MyAccountResponse> updateMyAccount(Principal principal, @RequestBody LoginUpdateVO update) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        loginService.get_Mypage_Modify(principal.getName(), update);
        return ResponseEntity.ok(MyAccountResponse.from(loginService.login(principal.getName())));
    }

}
