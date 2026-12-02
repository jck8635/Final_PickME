// 관리자 인증 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.member;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    private final AdminAccess admins;
    private final TokenService tokens;

    // 관리자 인증 컨트롤러 처리 메서드. 선언된 매개변수: AdminAccess admins, TokenService tokens.
    public AdminAuthController(AdminAccess admins, TokenService tokens) {
        this.admins = admins; this.tokens=tokens;
    }

    public record Credentials(String username, String password) {
    }

    @GetMapping("/me")
    // me 처리 메서드.
    public Map<String, Object> me() {
        Map<String, Object> result = new HashMap<>();

        result.put(
                "admin",
                AdminAccess.current()
                        ? Map.of("username", AdminAccess.currentName())
                        : null);

        result.put("configured", admins.available());

        return result;
    }

    @PostMapping("/login")
    // 로그인 처리 메서드.
    public Map<String, String> login(
            @RequestBody Credentials req,
            HttpServletRequest request,
            HttpServletResponse response) {

        tokens.limit("admin",req.username(),request.getRemoteAddr());
        var principal=admins.authenticate(req.username(),req.password());
        tokens.clearLimit("admin",req.username());
        return Map.of("username",principal.username(),"accessToken",tokens.issue(tokens.admin(principal.username()),request,response));
    }
    @PostMapping("/logout")
    // 로그아웃 처리 메서드. 선언된 매개변수: HttpServletRequest request,HttpServletResponse response.
    public Map<String,String> logout(HttpServletRequest request,HttpServletResponse response){tokens.logout(request,response);return Map.of("message","관리자 로그아웃되었습니다.");}
}
