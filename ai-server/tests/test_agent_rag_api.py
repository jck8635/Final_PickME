# 테스트 에이전트 검색 증강 생성 api — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
# pytest는 테스트 함수와 검증문을 실행하여 예상 결과와 실제 결과를 비교한다.
import pytest
from fastapi.testclient import TestClient
from app.main import app
from app.routers import history_rag, embedding, ai
from app.services.decision_agent import Plan
from app.services.decision_service import ConsultationError

client = TestClient(app)
RAG = {"text": "진로", "candidates": [{"decisionId": 1, "retrospectiveNote": "과거 회고"}]}


# 테스트 순위 계산 success 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_rank_success(monkeypatch):
    monkeypatch.setattr(
        history_rag, "generate", lambda *a, **k: '{"ranking":[{"decisionId":1,"score":90}]}'
    )
    response = client.post("/history/rag/rank", json=RAG)
    assert response.status_code == 200
    assert response.json()["ranking"][0]["score"] == 90


# 테스트 순위 계산 invalid 처리 단위. 입력: monkeypatch, reply. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@pytest.mark.parametrize(
    "reply",
    [
        "invalid",
        '{"ranking":[{"decisionId":2,"score":90}]}',
        '{"ranking":[{"decisionId":1,"score":101}]}',
    ],
)
def test_rank_invalid(monkeypatch, reply):
    monkeypatch.setattr(history_rag, "generate", lambda *a, **k: reply)
    assert client.post("/history/rag/rank", json=RAG).status_code == 503


# 테스트 순위 계산 empty candidates 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_rank_empty_candidates():
    assert (
        client.post("/history/rag/rank", json={"text": "진로", "candidates": []}).status_code == 422
    )


# 테스트 summary 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_summary(monkeypatch):
    monkeypatch.setattr(history_rag, "generate", lambda *a, **k: '{"summary":"과거 회고 [기록 1]"}')
    response = client.post("/history/rag/summary", json=RAG)
    assert response.status_code == 200
    assert "[기록 1]" in response.json()["summary"]


# 테스트 summary limit 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_summary_limit():
    assert (
        client.post(
            "/history/rag/summary",
            json={"text": "진로", "candidates": [{"decisionId": i} for i in range(4)]},
        ).status_code
        == 400
    )


# 테스트 임베딩 api 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_embedding_api(monkeypatch):
    monkeypatch.setattr(embedding, "create_embedding", lambda text: [0.1] * 768)
    response = client.post("/history/embedding", json={"text": "고민"})
    assert response.status_code == 200
    assert response.json()["dimension"] == 768


# 테스트 임베딩 api 오류 처리 단위. 입력: monkeypatch, error, status. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@pytest.mark.parametrize(
    "error,status", [(ValueError("blank"), 400), (RuntimeError("offline"), 503)]
)
def test_embedding_api_error(monkeypatch, error, status):
    # fail 처리 단위. 입력: text. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
    def fail(text):
        raise error

    monkeypatch.setattr(embedding, "create_embedding", fail)
    assert client.post("/history/embedding", json={"text": "고민"}).status_code == status


# 테스트 query api 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_query_api(monkeypatch):
    monkeypatch.setattr(embedding, "create_query_embedding", lambda text: [0.1] * 768)
    assert (
        client.post("/history/history/query-embedding", json={"text": "검색"}).json()["dimension"]
        == 768
    )


# 테스트 계획 api 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_plan_api(monkeypatch):
    monkeypatch.setattr(
        ai, "plan", lambda req: Plan(summary="분석", tools=["history"], missing=["예산은?"])
    )
    response = client.post("/decision/plan", json={"request": {"content": "고민"}})
    assert response.status_code == 200
    assert response.json()["missing"] == ["예산은?"]


# 테스트 평가 api 처리 단위. 입력: monkeypatch. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_evaluate_api(monkeypatch):
    # 평가 처리 단위. 입력: prompt, analysis, evidence. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
    def evaluate(prompt, analysis, evidence, *, request):
        assert request.content == "고민"
        assert "고민" in prompt
        assert evidence["history"] == "과거 회고"
        return "결과"

    monkeypatch.setattr(ai, "evaluate", evaluate)
    response = client.post(
        "/decision/evaluate",
        json={
            "request": {"content": "고민"},
            "analysis": {"summary": "분석"},
            "evidence": {"history": "과거 회고"},
        },
    )
    assert response.status_code == 200
    assert response.json()["result"] == "결과"


# 테스트 에이전트 api 장애 처리 단위. 입력: monkeypatch, endpoint, body. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@pytest.mark.parametrize(
    "endpoint,body",
    [
        ("plan", {"request": {"content": "고민"}}),
        ("evaluate", {"request": {"content": "고민"}, "analysis": {}, "evidence": {}}),
    ],
)
def test_agent_api_failure(monkeypatch, endpoint, body):
    # fail 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
    def fail(*args, **kwargs):
        raise ConsultationError("offline")

    monkeypatch.setattr(ai, endpoint, fail)
    assert client.post("/decision/" + endpoint, json=body).status_code == 503
