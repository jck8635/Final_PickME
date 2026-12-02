// 고민 기록 통계 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.history;
import com.pickme.member.LoginUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/history")
public class HistoryStatsController {
    private final HistoryStatsService statsService;
    // 고민 기록 통계 컨트롤러 처리 메서드. 선언된 매개변수: HistoryStatsService statsService.
    public HistoryStatsController(HistoryStatsService statsService) { this.statsService = statsService; }
    @GetMapping("/stats")
    // 조회 통계 처리 메서드.
    public HistoryStatsService.StatsResponse getStats() { return statsService.getStats(LoginUser.requireId()); }
}
