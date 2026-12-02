// 결정 에이전트 서비스 — 업무 처리 로직을 모아 호출 계층과 저장소 사이의 책임을 분리한다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
package com.pickme.decision;

import java.util.*;
import org.springframework.stereotype.Service;
import com.pickme.ai.AiClient;
import com.pickme.history.HistorySimilarService;
import com.pickme.member.UserProfileService;
import org.springframework.beans.factory.annotation.Value;

@Service
public class DecisionAgentService {
    private final AiClient ai;
    private final DecisionService decisions;
    private final HistorySimilarService history;
    private final UserProfileService profiles;
    private final boolean enabled;
    // 결정 에이전트 서비스 처리 메서드. 선언된 매개변수: AiClient ai, DecisionService decisions, HistorySimilarService history,.
    public DecisionAgentService(AiClient ai, DecisionService decisions, HistorySimilarService history,
            UserProfileService profiles,
            @Value("${pickme.agent.enabled:false}") boolean enabled) {
        this.ai=ai; this.decisions=decisions; this.history=history; this.profiles=profiles;
        this.enabled=enabled;
    }
    public record Outcome(String result, List<String> questions) {}
    // consult 처리 메서드. 선언된 매개변수: DecisionService.ConsultRequest req, Integer userId, boolean proceed.
    public Outcome consult(DecisionService.ConsultRequest req, Integer userId, boolean proceed) {
        if (!enabled) return new Outcome(decisions.consult(req,userId,userId==null?null:profiles.getProfile(userId)).result(), List.of());
        var prepared=decisions.prepare(req);
        var request=DecisionService.toAiRequest(prepared,null);
        var plan=ai.plan(request);
        if (!proceed && plan.missing()!=null && !plan.missing().isEmpty())
            return new Outcome(null,plan.missing().stream().limit(3).toList());
        Map<String,Object> evidence=new LinkedHashMap<>();
        var tools=plan.tools()==null?List.<String>of():plan.tools();
        for(String tool:new LinkedHashSet<>(tools)) {
            if(userId==null) break;
            try {
                switch(tool) {
                    case "profile" -> { var profile=profiles.getProfile(userId); if(profile!=null) evidence.put(tool,DecisionService.toAiRequest(prepared,profile).userProfile()); }
                    case "history" -> evidence.put(tool,history.search(userId,request.content()));
                    default -> { }
                }
            } catch(RuntimeException ex) { evidence.put(tool,Map.of("status","unavailable")); }
        }
        return new Outcome(ai.evaluate(request,plan,evidence),List.of());
    }
}
