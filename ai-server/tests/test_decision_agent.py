# 테스트 결정 에이전트 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
# pytest는 테스트 함수와 검증문을 실행하여 예상 결과와 실제 결과를 비교한다.
import pytest
from app.schemas.ai import DecisionRequest
from app.services import decision_agent
from app.services.decision_service import ConsultationError

# 테스트 계획 allowed tools 처리 단위. 입력: monkeypatch, tools. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@pytest.mark.parametrize('tools', [[], ['profile','history']])
def test_plan_allowed_tools(monkeypatch, tools):
    import json
    monkeypatch.setattr(decision_agent.gemini,'has_api_key',lambda:True)
    monkeypatch.setattr(decision_agent.gemini,'generate',lambda *a,**kw:json.dumps({'summary':'고민','tools':tools}))
    assert decision_agent.plan(DecisionRequest(content='고민')).tools == tools

# 테스트 reject unknown tool 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_reject_unknown_tool(monkeypatch):
    monkeypatch.setattr(decision_agent.gemini,'has_api_key',lambda:True)
    monkeypatch.setattr(decision_agent.gemini,'generate',lambda *a,**kw:'{"summary":"x","tools":["delete_db"]}')
    with pytest.raises(ConsultationError):
        decision_agent.plan(DecisionRequest(content='고민'))

# 테스트 evidence in evaluation 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_evidence_in_evaluation(monkeypatch):
    monkeypatch.setattr(decision_agent,'get_ai_consultation',lambda prompt:prompt)
    result=decision_agent.evaluate('현재 고민',{'summary':'분석'},{'history':'과거 회고'})
    assert '과거 회고' in result and '현재 고민' in result

# 테스트 reject memory tool 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_reject_memory_tool(monkeypatch):
    monkeypatch.setattr(decision_agent.gemini, 'has_api_key', lambda: True)
    monkeypatch.setattr(decision_agent.gemini, 'generate', lambda *a, **kw: '{"summary":"x","tools":["memory"]}')
    with pytest.raises(ConsultationError):
        decision_agent.plan(DecisionRequest(content='고민'))
