// 삭제된 회원 필터 — HTTP 요청 처리 과정에서 인증 또는 접근 조건을 검사한다. 여러 엔드포인트에 공통 검사를 적용하기 위한 방식이다.
package com.pickme.member;

import java.io.IOException;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class DeletedMemberFilter extends OncePerRequestFilter {

    private final UserRepository users;

    // 삭제된 회원 필터 처리 메서드. 선언된 매개변수: UserRepository users.
    public DeletedMemberFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    // do 필터 Internal 처리 메서드.
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        Integer id = LoginUser.currentIdOrNull();

        if (id != null && !users.existsById(id)) {
            var session = request.getSession(false);

            if (session != null) {
                session.invalidate();
            }

            SecurityContextHolder.clearContext();
        }

        chain.doFilter(request, response);
    }
}
