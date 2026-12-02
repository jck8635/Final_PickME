// 상태 확인 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.common;

import java.util.Map;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final Environment environment;

    // 상태 확인 컨트롤러 처리 메서드. 선언된 매개변수: Environment environment.
    public HealthController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping("/health")
    // 상태 확인 처리 메서드.
    public Map<String, String> health() {
        return Map.of(
                "service", "pickme-backend",
                "status", "ok");
    }

    @GetMapping("/health/test-environment")
    // 테스트 Environment 처리 메서드.
    public Map<String, Boolean> testEnvironment() {

        boolean isDev = environment.acceptsProfiles(
                Profiles.of("dev"));

        boolean isProd = environment.acceptsProfiles(
                Profiles.of("prod"));

        return Map.of(
                "testAllowed", isDev && !isProd);
    }
}
