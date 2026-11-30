package com.example.movie.commandVO;

import java.time.LocalDate;

/** 마이페이지 응답. pw(해시)·roles·ID_number는 내보내지 않는다 */
public record MyAccountResponse(String username, String nickname, String namena, Integer phone,
                                LocalDate birthDate, String gender, String job, String email) {

    public static MyAccountResponse from(LoginVO vo) {
        return new MyAccountResponse(vo.getUsername(), vo.getNickname(), vo.getNamena(), vo.getPhone(),
                vo.getBirthDate(), vo.getGender(), vo.getJob(), vo.getEmail());
    }
}
