// 고민 기록 유사 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.history;

import com.pickme.member.LoginUser;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/history")
public class HistorySimilarController {

    private final HistorySimilarService service;

    // 고민 기록 유사 컨트롤러 처리 메서드.
    public HistorySimilarController(
            HistorySimilarService service) {
        this.service = service;
    }

    public record SimilarRequest(String text) {
    }

    @PostMapping("/similar")
    // 검색 처리 메서드.
    public HistorySimilarService.SimilarResponse search(
            @RequestBody SimilarRequest request) {
        Integer userId = LoginUser.requireId();

        return service.search(userId, request.text());
    }
}
