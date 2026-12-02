// Jwt 보안 테스트 — 자동화 테스트로 입력과 실제 결과를 비교하여 회귀 오류를 발견한다.
// MockMvc는 실제 외부 서버 없이 Spring MVC 요청 처리 경로를 검증한다.
// JWT는 서명 검증을 통해 토큰의 무결성을 확인하는 인증 방식이다.
package com.pickme;
import org.junit.jupiter.api.Test;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class JwtSecurityTest extends SecurityTestSupport {
    @Test void tamperedSignatureRejected() throws Exception {
        var login=memberLogin(); String[] parts=login.token().split("\\.");
        parts[2]=(parts[2].startsWith("A")?"B":"A")+parts[2].substring(1);
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+String.join(".",parts))).andExpect(status().isUnauthorized());
    }
    @Test void malformedJwtRejected() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer invalid")).andExpect(status().isUnauthorized());
    }
    @Test void memberLogoutRevokesAccess() throws Exception {
        var login=memberLogin();
        mvc.perform(post("/api/auth/logout").with(csrf()).cookie(login.cookie()).header("Authorization","Bearer "+login.token())).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+login.token())).andExpect(status().isUnauthorized());
    }
}
