// 상담 컨트롤러 — HTTP 요청을 받아 입력과 인증 정보를 서비스에 전달하고 응답을 반환한다. HTTP 계층과 업무 로직을 분리하기 위한 구조다.
package com.pickme.chat;

import java.util.List;
import java.util.UUID;
import java.util.Map;
import org.springframework.web.bind.annotation.RequestHeader;
import com.pickme.member.LoginUser;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pickme.ai.AiClient;
import com.pickme.common.ApiException;

/** AI 상담. 실제 분석은 FastAPI(/chat) 가 합니다. */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private static final int MAX_INPUT_LENGTH = 1000;

    private final AiClient aiClient;
    private final ConversationStore conversations;

    // 상담 컨트롤러 처리 메서드. 선언된 매개변수: AiClient aiClient, ConversationStore conversations.
    public ChatController(AiClient aiClient, ConversationStore conversations) {
        this.aiClient = aiClient;
        this.conversations = conversations;
    }

    public record ChatRequest(String message, String tone) {
    }

    /** 결정 도우미로 넘길 정리 결과. content 는 원문 질문(결정 도우미 '고민 내용'에 미리 채움). */
    public record DecisionDraft(String title, String category, List<String> options, String content) {
    }

    public record ChatResponse(String reply, DecisionDraft parsedData, boolean isCrisis) {
    }

    @PostMapping
    // send 처리 메서드. 선언된 매개변수: @RequestBody ChatRequest req,.
    public ChatResponse send(@RequestBody ChatRequest req,
            @RequestHeader(value = "X-Counseling-Session", required = false) UUID sessionId) {
        String message = req.message() == null ? "" : req.message();
        if (message.isBlank())
            throw ApiException.badRequest("고민 내용을 입력해 주세요.");
        if (message.length() > MAX_INPUT_LENGTH) {
            throw ApiException.badRequest("입력은 " + MAX_INPUT_LENGTH + "자 이내로 작성해 주세요.");
        }
        String tone = req.tone() == null ? "empathy" : req.tone();

        if (!List.of("empathy", "logic", "neutral").contains(tone))
            tone = "empathy";
        Integer userId = LoginUser.currentIdOrNull();
        var context = Map.of("tone", tone);
        UUID storedId = conversations.begin(userId, sessionId, message, tone, message, "chat", context);
        AiClient.ChatResult result = aiClient.chat(message, tone);
        conversations.finish(userId, storedId, result.reply(), "chat", context);
        AiClient.ParsedDecision parsed = result.isCrisis() ? null : result.parsedData();
        DecisionDraft draft = null;
        if (parsed != null && parsed.options() != null && parsed.options().size() >= 2) {
            draft = new DecisionDraft(
                    parsed.title() == null ? "" : parsed.title(),
                    parsed.category() == null || parsed.category().isBlank() ? "기타" : parsed.category(),
                    parsed.options(),
                    message.strip());
        }
        return new ChatResponse(result.reply(), draft, result.isCrisis());
    }
}
