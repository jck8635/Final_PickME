// 고민 기록 임베딩 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.

package com.pickme.history;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pickme.member.LoginUser;

@RestController
@RequestMapping("/api/history")
public class HistoryEmbeddingController {

    private final HistoryEmbeddingService embeddingService;
    private final HistoryEmbeddingBatchService batchService;

    // 고민 기록 임베딩 컨트롤러 처리 메서드.
    public HistoryEmbeddingController(
            HistoryEmbeddingService embeddingService,
            HistoryEmbeddingBatchService batchService) {

        this.embeddingService = embeddingService;
        this.batchService = batchService;
    }

    @PostMapping("/{id}/embedding")
    // 생성 처리 메서드.
    public HistoryEmbeddingService.EmbeddingResult generate(
            @PathVariable("id") Integer id) {

        return embeddingService.generate(
                id,
                LoginUser.requireId());
    }

    @PostMapping("/embedding/batch")
    // 생성 일괄 처리 처리 메서드.
    public HistoryEmbeddingBatchService.BatchResult generateBatch() {

        Integer userId = LoginUser.requireId();

        return batchService.generateMissing(userId);
    }
}
