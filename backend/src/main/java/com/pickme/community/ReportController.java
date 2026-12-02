// 신고 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.community;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.pickme.member.AdminAccess;

@RestController
@RequestMapping("/api/community")
public class ReportController {

    private final ReportService reports;
    private final AdminAccess admins;

    // 신고 컨트롤러 처리 메서드.
    public ReportController(
            ReportService reports,
            AdminAccess admins) {

        this.reports = reports;
        this.admins = admins;
    }

    public record ReportRequest(String reason) {
    }

    @GetMapping("/reporting")
    // available 처리 메서드.
    public Map<String, Boolean> available() {
        return Map.of("available", admins.available());
    }

    @PostMapping("/posts/{id}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    // 신고 처리 메서드.
    public Map<String, String> report(
            @PathVariable("id") Integer id,
            @RequestBody ReportRequest req) {

        reports.report(id, req.reason());

        return Map.of("message", "신고가 접수되었습니다.");
    }
}
