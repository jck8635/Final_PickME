// 고민 기록 서비스 — 업무 처리 로직을 모아 호출 계층과 저장소 사이의 책임을 분리한다.
// 트랜잭션 경계를 지정해 관련 DB 변경을 하나의 작업 단위로 관리한다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
package com.pickme.history;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.pickme.common.ApiException;
import com.pickme.common.Categories;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class HistoryService {

    private static final Logger log = LoggerFactory.getLogger(HistoryService.class);

    private final DecisionRepository decisions;
    private final ObjectMapper objectMapper;
    private final HistoryEmbeddingService historyEmbeddingService;

    // 고민 기록 서비스 처리 메서드.
    public HistoryService(
            DecisionRepository decisions,
            ObjectMapper objectMapper,
            HistoryEmbeddingService historyEmbeddingService) {

        this.decisions = decisions;
        this.objectMapper = objectMapper;
        this.historyEmbeddingService = historyEmbeddingService;
    }

    public record OptionView(String title, String note) {
    }

    public record HistoryItem(
            Integer id,
            String title,
            String dilemma,
            String category,
            Instant createdAt,
            List<OptionView> options,
            String result,
            List<String> categories,
            String style,
            String conditions,
            String criteria,
            boolean bookmarked,
            String actualChoice,
            Integer satisfactionScore,
            String retrospectiveNote) {
    }

    public record HistoryPage(
            List<HistoryItem> items,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    /**
     * 기존 전체 목록 API용 메서드.
     * 기존 호출 코드와의 호환성을 위해 유지합니다.
     */
    @Transactional(readOnly = true)
    // 목록 처리 메서드.
    public List<HistoryItem> list(
            Integer userId,
            String query,
            String category,
            boolean bookmarkedOnly,
            String sortBy) {

        String cat = category == null
                || category.isBlank()
                || Categories.ALL.equals(category)
                        ? null
                        : category;

        String q = query == null ? "" : query.strip();

        String pattern = q.isEmpty()
                ? null
                : "%" + escapeLike(q.toLowerCase(Locale.ROOT)) + "%";

        return decisions.search(
                userId,
                cat,
                bookmarkedOnly,
                pattern,
                historySort(sortBy))
                .stream()
                .map(this::toItem)
                .toList();
    }

    /**
     * 페이지 단위 목록 조회.
     * page는 0부터 시작하며 size는 1~100만 허용합니다.
     */
    @Transactional(readOnly = true)
    // 화면 처리 메서드.
    public HistoryPage page(
            Integer userId,
            String query,
            String category,
            boolean bookmarkedOnly,
            String sortBy,
            int page,
            int size) {

        if (page < 0
                || size < 1
                || size > 100
                || (long) page * size > Integer.MAX_VALUE) {
            throw ApiException.badRequest(
                    "페이지는 0 이상, 페이지 크기는 1~100으로 입력해주세요.");
        }

        String cat = category == null
                || category.isBlank()
                || Categories.ALL.equals(category)
                        ? null
                        : category;

        String q = query == null ? "" : query.strip();

        String pattern = q.isEmpty()
                ? null
                : "%" + escapeLike(q.toLowerCase(Locale.ROOT)) + "%";

        Page<Decision> found = decisions.searchPage(
                userId,
                cat,
                bookmarkedOnly,
                pattern,
                PageRequest.of(page, size, historySort(sortBy)));

        return new HistoryPage(
                found.getContent().stream()
                        .map(this::toItem)
                        .toList(),
                found.getNumber(),
                found.getSize(),
                found.getTotalElements(),
                found.getTotalPages());
    }

    /**
     * 생성 시각이 같아도 페이지 사이의 순서가 일정하도록
     * 마지막 정렬 조건에 id를 추가합니다.
     */
    // 고민 기록 Sort 처리 메서드. 선언된 매개변수: String sortBy.
    private static Sort historySort(String sortBy) {
        return "oldest".equals(sortBy)
                ? Sort.by(
                        Sort.Order.asc("createdAt"),
                        Sort.Order.asc("id"))
                : Sort.by(
                        Sort.Order.desc("bookmarked"),
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id"));
    }

    @Transactional(readOnly = true)
    // 상세 처리 메서드. 선언된 매개변수: Integer id, Integer userId.
    public HistoryItem detail(Integer id, Integer userId) {
        return toItem(find(id, userId));
    }

    @Transactional
    // 상태 전환 Bookmark 처리 메서드. 선언된 매개변수: Integer id, Integer userId.
    public boolean toggleBookmark(Integer id, Integer userId) {
        Decision d = find(id, userId);
        d.setBookmarked(!d.isBookmarked());
        return d.isBookmarked();
    }

    @Transactional
    // 갱신 Retrospective 처리 메서드.
    public HistoryItem updateRetrospective(
            Integer id,
            Integer userId,
            String actualChoice,
            Object score,
            String note) {

        Integer satisfaction = parseScore(score);

        Decision d = find(id, userId);

        d.setActualChoice(blankToNull(actualChoice));
        d.setSatisfactionScore(satisfaction);
        d.setRetrospectiveNote(blankToNull(note));

        // 회고 저장이 정상적으로 완료된 후 임베딩 갱신
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    // after Commit 처리 메서드.
                    public void afterCommit() {
                        try {
                            historyEmbeddingService.generate(id, userId);

                            log.info(
                                    "회고 임베딩 갱신 완료: decisionId={}, userId={}",
                                    id, userId);

                        } catch (Exception e) {
                            log.warn(
                                    "회고 임베딩 갱신 실패: decisionId={}, userId={}",
                                    id, userId, e);
                        }
                    }
                });

        return toItem(d);
    }

    @Transactional
    // 삭제 처리 메서드. 선언된 매개변수: Integer id, Integer userId.
    public void delete(Integer id, Integer userId) {
        decisions.delete(find(id, userId));
    }

    @Transactional
    // clear 처리 메서드. 선언된 매개변수: Integer userId.
    public int clear(Integer userId) {
        return decisions.deleteAllByUserId(userId);
    }

    // 검색 처리 메서드. 선언된 매개변수: Integer id, Integer userId.
    private Decision find(Integer id, Integer userId) {
        return decisions.findByIdAndUserId(id, userId)
                .orElseThrow(
                        () -> ApiException.notFound("기록을 찾을 수 없습니다."));
    }

    static Integer parseScore(Object score) {
        if (score == null
                || (score instanceof String s && s.isBlank())) {
            return null;
        }

        int value;

        try {
            value = score instanceof Number n
                    ? n.intValue()
                    : Integer.parseInt(score.toString().strip());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("잘못된 만족도 점수 형식입니다.");
        }

        if (value < 1 || value > 5) {
            throw ApiException.badRequest(
                    "만족도 점수는 1점에서 5점 사이여야 합니다.");
        }

        return value;
    }

    // 변환 Item 처리 메서드. 선언된 매개변수: Decision d.
    private HistoryItem toItem(Decision d) {
        List<OptionView> options = new ArrayList<>();
        List<String> categories = new ArrayList<>();

        String result = null;
        String style = null;
        String conditions = null;
        String criteria = null;

        if (d.getResultJson() != null
                && !d.getResultJson().isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(d.getResultJson());

                // 일부 DB 드라이버가 JSON을 문자열로 감싼 경우 처리합니다.
                if (root.isString()) {
                    root = objectMapper.readTree(root.asString());
                }

                for (JsonNode opt : root.path("options")) {
                    if (opt.isString()) {
                        options.add(new OptionView(opt.asString(), ""));
                    } else {
                        options.add(new OptionView(
                                opt.path("title").asString(""),
                                opt.path("note").asString("")));
                    }
                }

                for (JsonNode c : root.path("categories")) {
                    categories.add(c.asString());
                }

                result = textOrNull(root, "result");
                style = textOrNull(root, "style");
                conditions = textOrNull(root, "conditions");
                criteria = textOrNull(root, "criteria");

            } catch (JacksonException ignored) {
                // 기존 JSON 형식이 깨졌더라도 기록 자체는 표시합니다.
            }
        }

        return new HistoryItem(
                d.getId(),
                d.getTitle(),
                d.getQuestion(),
                d.getCategory(),
                d.getCreatedAt(),
                options,
                result,
                categories,
                style,
                conditions,
                criteria,
                d.isBookmarked(),
                d.getActualChoice(),
                d.getSatisfactionScore(),
                d.getRetrospectiveNote());
    }

    String toJson(Map<String, Object> value) {
        return objectMapper.writeValueAsString(value);
    }

    // text Or Null 처리 메서드. 선언된 매개변수: JsonNode node, String field.
    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull()
                ? null
                : value.asString();
    }

    // blank 변환 Null 처리 메서드. 선언된 매개변수: String value.
    private static String blankToNull(String value) {
        return value == null || value.isBlank()
                ? null
                : value.strip();
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
