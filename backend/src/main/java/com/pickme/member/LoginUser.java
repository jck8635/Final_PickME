// 로그인 사용자 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
package com.pickme.member;

import java.io.Serializable;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.pickme.common.ApiException;

/** JWT 검증 후 생성되는 로그인 정보(인증 principal). Flask 의 session['user_id'] 에 해당. */
public record LoginUser(Integer id) implements Serializable {

    /** 로그인하지 않았으면 null */
    // current Id Or Null 처리 메서드.
    public static Integer currentIdOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser user) {
            return user.id();
        }
        return null;
    }

    /** 로그인하지 않았으면 401 */
    // 필수 조건 확인 Id 처리 메서드.
    public static Integer requireId() {
        Integer id = currentIdOrNull();
        if (id == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return id;
    }
}
