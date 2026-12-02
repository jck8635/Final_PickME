// 고민 기록 임베딩 서비스 — 업무 처리 로직을 모아 호출 계층과 저장소 사이의 책임을 분리한다.
// JdbcTemplate은 SQL 실행과 결과 매핑을 담당한다. 바인딩 매개변수는 입력값을 SQL 문자열과 분리한다.
// 트랜잭션 경계를 지정해 관련 DB 변경을 하나의 작업 단위로 관리한다.
// pgvector의 벡터 거리 연산을 이용해 의미가 비슷한 기록을 찾는다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.

package com.pickme.history;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import com.pickme.ai.AiClient;
import com.pickme.common.ApiException;

@Service
public class HistoryEmbeddingService {

    private final DecisionRepository decisions;
    private final AiClient aiClient;
    private final JdbcTemplate jdbcTemplate;

    // 고민 기록 임베딩 서비스 처리 메서드.
    public HistoryEmbeddingService(
            DecisionRepository decisions,
            AiClient aiClient,
            JdbcTemplate jdbcTemplate) {
        this.decisions = decisions;
        this.aiClient = aiClient;
        this.jdbcTemplate = jdbcTemplate;
    }

    public record EmbeddingResult(
            Integer decisionId,
            Integer userId,
            String model,
            int dimension,
            String status) {
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    // 생성 처리 메서드.
    public EmbeddingResult generate(
            Integer decisionId,
            Integer userId) {

        // 반드시 로그인한 사용자의 기록만 조회
        Decision decision = decisions
                .findByIdAndUserId(decisionId, userId)
                .orElseThrow(() -> ApiException.notFound(
                        "결정 기록을 찾을 수 없습니다."));

        // 제목과 고민 내용을 결합
        String text = buildText(decision);

        // 원본 내용 변경 여부 확인용 해시
        String sourceHash = sha256(text);

        // FastAPI -> Gemini 임베딩 생성
        AiClient.EmbeddingResponse response = aiClient.createEmbedding(text);

        // PostgreSQL pgvector 형식으로 변환
        String vector = toVector(response.embedding());

        // 동일 decision_id가 있으면 갱신
        String sql = """
                INSERT INTO public.decision_embedding (
                    decision_id,
                    user_id,
                    embedding,
                    model_name,
                    source_hash
                )
                VALUES (?, ?, ?::extensions.vector, ?, ?)
                ON CONFLICT (decision_id)
                DO UPDATE SET
                    user_id = EXCLUDED.user_id,
                    embedding = EXCLUDED.embedding,
                    model_name = EXCLUDED.model_name,
                    source_hash = EXCLUDED.source_hash,
                    updated_at = NOW()
                """;

        jdbcTemplate.update(
                sql,
                decisionId,
                userId,
                vector,
                response.model(),
                sourceHash);

        return new EmbeddingResult(
                decisionId,
                userId,
                response.model(),
                response.dimension(),
                "saved");
    }

    // 구성 Text 처리 메서드. 선언된 매개변수: Decision decision.
    private static String buildText(Decision decision) {
        String title = decision.getTitle() == null
                ? ""
                : decision.getTitle().strip();

        String question = decision.getQuestion() == null
                ? ""
                : decision.getQuestion().strip();

        String actualChoice = decision.getActualChoice() == null
                ? ""
                : decision.getActualChoice().strip();

        String retrospectiveNote = decision.getRetrospectiveNote() == null
                ? ""
                : decision.getRetrospectiveNote().strip();

        Integer satisfactionScore = decision.getSatisfactionScore();

        StringBuilder text = new StringBuilder();

        text.append("제목: ").append(title);
        text.append("\n고민: ").append(question);

        if (!actualChoice.isBlank()) {
            text.append("\n실제 선택: ").append(actualChoice);
        }

        if (satisfactionScore != null) {
            text.append("\n만족도: ")
                    .append(satisfactionScore)
                    .append("/5");
        }

        if (!retrospectiveNote.isBlank()) {
            text.append("\n회고: ").append(retrospectiveNote);
        }

        String result = text.toString();

        if (result.length() > 10000) {
            result = result.substring(0, 10000);
        }

        return result;
    }

    // 변환 Vector 처리 메서드. 선언된 매개변수: List<Double> values.
    private static String toVector(List<Double> values) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            Double value = values.get(i);

            if (value == null || !Double.isFinite(value)) {
                throw new IllegalArgumentException(
                        "유효하지 않은 임베딩 값입니다.");
            }

            if (i > 0) {
                builder.append(",");
            }
            builder.append(value);
        }
        return builder.append("]").toString();
    }

    // sha256 처리 메서드. 선언된 매개변수: String text.
    private static String sha256(String text) {
        try {
            byte[] hash = MessageDigest
                    .getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
