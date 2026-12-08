// Ai 클라이언트 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
package com.pickme.ai;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pickme.common.ApiException;

/**
 * FastAPI(AI 서버) 호출. FastAPI 의 오류 {"detail": "..."} 는 같은 상태코드의 ApiException 으로
 * 바꿉니다.
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final RestClient aiRestClient;

    // Ai 클라이언트 처리 메서드. 선언된 매개변수: RestClient aiRestClient.
    public AiClient(RestClient aiRestClient) {
        this.aiRestClient = aiRestClient;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ParsedDecision(String title, String category, List<String> options) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChatResult(
            String reply,
            @JsonProperty("parsed_data") ParsedDecision parsedData,
            @JsonProperty("is_crisis") boolean isCrisis) {
    }

    public record DecisionOption(String title, String note) {
    }

      // [마이페이지 사용자 정보] AI 서버의 user_profile 과 같은 구조
    public record UserProfileForAi(
            String region, String occupation, String mbti,
            List<String> interests, List<String> dislikedFoods, String bio) {
    }

    // [요청 양식] user_profile 칸 추가. JSON 키 이름을 "user_profile" 로 고정합니다.
    public record DecisionRequest(
            List<String> categories, String style, String title, String content,
            String conditions, List<DecisionOption> options, String criteria,
            @JsonProperty("user_profile") UserProfileForAi userProfile) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DecisionResult(String result) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ErrorBody(Object detail) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EmbeddingResponse(
            String model,
            int dimension,
            List<Double> embedding) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record QueryEmbeddingResponse(
            String model,
            int dimension,
            List<Double> embedding) {
    }

    // 생성 Query 임베딩 처리 메서드. 선언된 매개변수: String text.
    public QueryEmbeddingResponse createQueryEmbedding(String text) {
        QueryEmbeddingResponse response = post(
                "/history/history/query-embedding",
                Map.of("text", text),
                QueryEmbeddingResponse.class);

        if (response == null
                || response.embedding() == null
                || response.embedding().size() != 768) {
            throw new IllegalStateException(
                    "검색용 임베딩 생성에 실패했습니다.");
        }

        return response;
    }

    // 생성 임베딩 처리 메서드. 선언된 매개변수: String text.
    public EmbeddingResponse createEmbedding(String text) {
        EmbeddingResponse response = post(
                "/history/embedding",
                Map.of("text", text),
                EmbeddingResponse.class);

        if (response.embedding() == null
                || response.dimension() != 768
                || response.embedding().size() != 768) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "AI 임베딩 차원이 올바르지 않습니다.");
        }

        return response;
    }

    // 상담 처리 메서드. 선언된 매개변수: String message, String tone.
    public ChatResult chat(String message, String tone) {
        return post("/chat", Map.of("message", message, "tone", tone), ChatResult.class);
    }

    public record AgentPlan(String summary, List<String> tools, List<String> missing) {}
    // 계획 처리 메서드. 선언된 매개변수: DecisionRequest request.
    public AgentPlan plan(DecisionRequest request) {
        return post("/decision/plan", Map.of("request",request), AgentPlan.class);
    }
    // 평가 처리 메서드. 선언된 매개변수: DecisionRequest request, AgentPlan plan, Map<String,Object> evidence.
    public String evaluate(DecisionRequest request, AgentPlan plan, Map<String,Object> evidence) {
        return post("/decision/evaluate", Map.of("request", request, "analysis", plan, "evidence", evidence), DecisionResult.class).result();
    }

    // consult 처리 메서드. 선언된 매개변수: DecisionRequest request.
    public String consult(DecisionRequest request) {
        return post("/decision/consult", request, DecisionResult.class).result();
    }

    public record HistoryRank(Integer decisionId, int score) {}
    public record HistoryRanking(List<HistoryRank> ranking) {}
    public record HistorySummary(String summary) {}

    // 순위 계산 고민 기록 처리 메서드. 선언된 매개변수: String text, List<?> candidates.
    public HistoryRanking rankHistory(String text, List<?> candidates) {
        return post("/history/rag/rank", Map.of("text", text, "candidates", candidates), HistoryRanking.class);
    }

    // 요약 고민 기록 처리 메서드. 선언된 매개변수: String text, List<?> candidates.
    public HistorySummary summarizeHistory(String text, List<?> candidates) {
        return post("/history/rag/summary", Map.of("text", text, "candidates", candidates), HistorySummary.class);
    }

    // [역질문] AI 서버의 /decision/questions 를 호출해 질문 목록을 받아옵니다.
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record QuestionResult(List<String> questions) {
    }

    // questions 처리 메서드. 선언된 매개변수: DecisionRequest request.
    public List<String> questions(DecisionRequest request) {
        // 기존 post() 함수를 그대로 써서 연결 실패와 오류 처리도 같은 방식으로 합니다.
        return post("/decision/questions", request, QuestionResult.class).questions();
    }

    // 게시글 처리 메서드. 선언된 매개변수: String uri, Object body, Class<T> type.
    public record SatisfactionPrediction(double score, String model,
            @JsonProperty("synthetic_only") boolean syntheticOnly) {}

    public SatisfactionPrediction predictSatisfaction(Map<String, Double> input) {
        return post("/prediction/satisfaction", input, SatisfactionPrediction.class);
    }

    private <T> T post(String uri, Object body, Class<T> type) {
        try {
            T result = aiRestClient.post()
                    .uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(type);
            if (result == null) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI 서버 응답이 비어 있습니다.");
            }
            return result;
        } catch (RestClientResponseException e) {
            HttpStatus status = HttpStatus.resolve(e.getStatusCode().value());
            String message = detailOf(e);
            if (status != null && status.is4xxClientError() && message != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, message);
            }
            log.warn("AI 서버 오류 {} {}: {}", uri, e.getStatusCode(), e.getResponseBodyAsString());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    message != null ? message : "AI 응답을 받지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } catch (RestClientException e) {
            log.warn("AI 서버 연결 실패 {}: {}", uri, e.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI 서버에 연결할 수 없습니다. FastAPI(8000) 가 실행 중인지 확인해 주세요.");
        }
    }

    // 상세 Of 처리 메서드. 선언된 매개변수: RestClientResponseException e.
    private static String detailOf(RestClientResponseException e) {
        try {
            ErrorBody body = e.getResponseBodyAs(ErrorBody.class);
            if (body != null && body.detail() instanceof String s && !s.isBlank()) {
                return s;
            }
        } catch (RuntimeException ignored) {
            // 형식이 다르면 기본 메시지 사용 (예: 422 검증 오류는 detail 이 배열)
        }
        return null;
    }
}
