package com.pickme.decision;

import java.util.Map;
import java.util.Set;
import com.pickme.ai.AiClient;
import com.pickme.common.ApiException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SatisfactionController {
    private final AiClient ai;
    public SatisfactionController(AiClient ai) { this.ai = ai; }

    @PostMapping("/api/decisions/predict-satisfaction")
    public AiClient.SatisfactionPrediction predict(@RequestBody Map<String, Double> input) {
        if (!input.keySet().equals(Set.of("budget_fit", "condition_fit", "preference_fit", "past_satisfaction"))
                || input.values().stream().anyMatch(v -> v == null || !Double.isFinite(v) || v < 0 || v > 1)) {
            throw ApiException.badRequest("모든 평가 항목은 0~1 사이여야 합니다.");
        }
        return ai.predictSatisfaction(input);
    }
}
