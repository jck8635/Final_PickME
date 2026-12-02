// 고민 기록 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.history;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.pickme.member.LoginUser;

@RestController
@RequestMapping("/api/history")
public class HistoryController {

    private final HistoryService historyService;

    // 고민 기록 컨트롤러 처리 메서드. 선언된 매개변수: HistoryService historyService.
    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    public record RetrospectiveRequest(
            String actualChoice,
            Object satisfactionScore,
            String retrospectiveNote) {
    }

    /**
     * 기존 배열 응답을 유지하는 API.
     */
    @GetMapping
    // 목록 처리 메서드.
    public List<HistoryService.HistoryItem> list(
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(name = "category", defaultValue = "전체")
            String category,
            @RequestParam(name = "bookmarked", defaultValue = "false")
            boolean bookmarked,
            @RequestParam(name = "sort", defaultValue = "latest")
            String sort) {

        return historyService.list(
                LoginUser.requireId(),
                q.length() > 100 ? q.substring(0, 100) : q,
                category,
                bookmarked,
                sort);
    }

    /**
     * 페이지 조회 API.
     * 예: GET /api/history/page?page=0&size=10
     */
    @GetMapping("/page")
    // 화면 처리 메서드.
    public HistoryService.HistoryPage page(
            @RequestParam(name = "q", defaultValue = "") String q,
            @RequestParam(name = "category", defaultValue = "전체")
            String category,
            @RequestParam(name = "bookmarked", defaultValue = "false")
            boolean bookmarked,
            @RequestParam(name = "sort", defaultValue = "latest")
            String sort,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return historyService.page(
                LoginUser.requireId(),
                q.length() > 100 ? q.substring(0, 100) : q,
                category,
                bookmarked,
                sort,
                page,
                size);
    }

    @GetMapping("/{id}")
    // 상세 처리 메서드. 선언된 매개변수: @PathVariable("id".
    public HistoryService.HistoryItem detail(@PathVariable("id") Integer id) {
        return historyService.detail(id, LoginUser.requireId());
    }

    @PostMapping("/{id}/bookmark")
    // 상태 전환 Bookmark 처리 메서드.
    public Map<String, Boolean> toggleBookmark(
            @PathVariable("id") Integer id) {

        return Map.of(
                "bookmarked",
                historyService.toggleBookmark(id, LoginUser.requireId()));
    }

    @PutMapping("/{id}/retrospective")
    // 갱신 Retrospective 처리 메서드.
    public HistoryService.HistoryItem updateRetrospective(
            @PathVariable("id") Integer id,
            @RequestBody RetrospectiveRequest req) {

        return historyService.updateRetrospective(
                id,
                LoginUser.requireId(),
                req.actualChoice(),
                req.satisfactionScore(),
                req.retrospectiveNote());
    }

    @DeleteMapping("/{id}")
    // 삭제 처리 메서드.
    public Map<String, Boolean> delete(
            @PathVariable("id") Integer id) {

        historyService.delete(id, LoginUser.requireId());
        return Map.of("success", true);
    }

    @DeleteMapping
    // clear 처리 메서드.
    public Map<String, Integer> clear() {
        return Map.of(
                "deleted",
                historyService.clear(LoginUser.requireId()));
    }
}
