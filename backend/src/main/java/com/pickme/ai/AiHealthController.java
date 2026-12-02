// Ai 상태 확인 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
package com.pickme.ai;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** React -> Spring -> FastAPI 연결 확인용. AI상담/결정도우미 API 는 이 패키지에 추가합니다. */
@RestController
@RequestMapping("/api/ai")
public class AiHealthController {

    private final RestClient aiRestClient;

    // Ai 상태 확인 컨트롤러 처리 메서드. 선언된 매개변수: RestClient aiRestClient.
    public AiHealthController(RestClient aiRestClient) {
        this.aiRestClient = aiRestClient;
    }

    @GetMapping("/health")
    // 상태 확인 처리 메서드.
    public Map<String, String> health() {
        try {
            aiRestClient.get().uri("/health").retrieve().toBodilessEntity();
            return Map.of("service", "pickme-ai", "status", "ok");
        } catch (RestClientException e) {
            return Map.of("service", "pickme-ai", "status", "down");
        }
    }
}
