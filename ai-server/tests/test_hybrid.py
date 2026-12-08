import pytest
from app.core.config import Settings
from app.schemas.ai import DecisionRequest
from app.services import hybrid, gemini, decision_service


@pytest.fixture
def req():
    return DecisionRequest(content="A 80만원 B 110만원", categories=["소비/쇼핑"])


@pytest.mark.parametrize("mode", ["off", "fallback", "local"])
def test_modes(monkeypatch, req, mode):
    monkeypatch.setattr(hybrid, "get_settings", lambda: Settings(local_llm_mode=mode))
    monkeypatch.setattr(decision_service, "get_ai_consultation", lambda p: "기존")
    monkeypatch.setattr(gemini, "has_api_key", lambda: True)
    monkeypatch.setattr(gemini, "generate", lambda *a, **k: "클라우드")
    monkeypatch.setattr(hybrid, "local_generate", lambda *a: "로컬")
    assert (
        hybrid.consult_with_router(req, "원본")
        == {"off": "기존", "fallback": "클라우드", "local": "로컬"}[mode]
    )


def test_fallback(monkeypatch, req):
    monkeypatch.setattr(hybrid, "get_settings", lambda: Settings(local_llm_mode="fallback"))
    monkeypatch.setattr(gemini, "has_api_key", lambda: True)

    def fail(*a, **k):
        raise gemini.GeminiUnavailable("test")

    monkeypatch.setattr(gemini, "generate", fail)
    monkeypatch.setattr(hybrid, "local_generate", lambda *a: "로컬")
    assert hybrid.consult_with_router(req, "원본") == "로컬"


def test_local_failure(monkeypatch, req):
    monkeypatch.setattr(hybrid, "get_settings", lambda: Settings(local_llm_mode="local"))

    def fail(*a):
        raise ValueError("test")

    monkeypatch.setattr(hybrid, "local_generate", fail)
    with pytest.raises(decision_service.ConsultationError):
        hybrid.consult_with_router(req, "원본")


def test_other_category(monkeypatch, req):
    req.categories = ["진로/직업"]
    monkeypatch.setattr(hybrid, "get_settings", lambda: Settings(local_llm_mode="local"))
    monkeypatch.setattr(decision_service, "get_ai_consultation", lambda p: "기존")
    assert hybrid.consult_with_router(req, "원본") == "기존"


def test_remote_http_rejected(req):
    with pytest.raises(ValueError):
        hybrid.local_generate(
            req, Settings(local_llm_url="http://example.com", local_llm_token="x" * 32)
        )


def test_gateway_auth(monkeypatch):
    from fastapi.testclient import TestClient
    from local_gateway.main import app

    monkeypatch.setenv("LOCAL_LLM_TOKEN", "x" * 32)
    assert TestClient(app).post("/generate", json={"prompt": "test"}).status_code == 401


def test_prompt_excludes_profile(req):
    import json

    data = json.loads(hybrid.compact_prompt(req).split("\n", 1)[1])
    assert "user_profile" not in data
    assert data["content"] == req.content


@pytest.mark.parametrize("warm,expected", [(True, 35), (False, 100)])
def test_gateway_timeout_and_idle(monkeypatch, warm, expected):
    from fastapi.testclient import TestClient
    from local_gateway import main
    from unittest.mock import MagicMock

    monkeypatch.setenv("LOCAL_LLM_TOKEN", "x" * 32)
    monkeypatch.setattr(main, "model_loaded", lambda: warm)
    client = MagicMock()
    client.__enter__.return_value = client
    client.post.return_value.json.return_value = {"response": "정상", "done_reason": "stop"}
    factory = MagicMock(return_value=client)
    # Construct TestClient before replacing the shared httpx.Client symbol.
    with TestClient(main.app) as api:
        monkeypatch.setattr(main.httpx, "Client", factory)
        response = api.post(
            "/generate", json={"prompt": "test"}, headers={"Authorization": "Bearer " + "x" * 32}
        )
    assert response.status_code == 200
    assert factory.call_args.kwargs["timeout"].read == expected
    assert client.post.call_args.kwargs["json"]["keep_alive"] == "10m"


def test_local_timeout_not_capped_at_40(monkeypatch, req):
    from unittest.mock import MagicMock

    client = MagicMock()
    client.__enter__.return_value = client
    client.post.return_value.json.return_value = {"response": "정상", "done_reason": "stop"}
    factory = MagicMock(return_value=client)
    monkeypatch.setattr(hybrid.httpx, "Client", factory)
    assert (
        hybrid.local_generate(
            req,
            Settings(
                local_llm_url="http://127.0.0.1:8765",
                local_llm_token="x" * 32,
                local_llm_timeout_s=110,
            ),
        )
        == "정상"
    )
    assert factory.call_args.kwargs["timeout"].read == 110


@pytest.mark.parametrize(
    "mode,fail_plan,fail_eval,expected",
    [
        ("off", False, False, "기존"),
        ("fallback", False, False, "클라우드"),
        ("local", False, False, "로컬"),
        ("fallback", True, False, "로컬"),
        ("fallback", False, True, "로컬"),
    ],
)
def test_agent_http_routes(monkeypatch, req, mode, fail_plan, fail_eval, expected):
    from fastapi import FastAPI
    from fastapi.testclient import TestClient
    from app.routers.ai import router
    from app.services import decision_agent

    settings = Settings(local_llm_mode=mode)
    monkeypatch.setattr(hybrid, "get_settings", lambda: settings)
    monkeypatch.setattr(decision_agent, "get_settings", lambda: settings)
    monkeypatch.setattr(gemini, "has_api_key", lambda: True)

    def generate(prompt, **kwargs):
        if getattr(kwargs.get("config"), "response_schema", None) is not None:
            if fail_plan:
                raise gemini.GeminiUnavailable("test")
            return '{"summary":"분석","tools":["history"],"missing":[]}'
        if fail_eval:
            raise gemini.GeminiUnavailable("test")
        assert "PRIVATE_HISTORY" in prompt
        return "클라우드"

    monkeypatch.setattr(gemini, "generate", generate)
    monkeypatch.setattr(decision_service, "get_ai_consultation", lambda p: "기존")

    def local(r, settings):
        assert "PRIVATE_HISTORY" not in hybrid.compact_prompt(r)
        return "로컬"

    monkeypatch.setattr(hybrid, "local_generate", local)
    app = FastAPI()
    app.include_router(router)
    with TestClient(app) as client:
        data = req.model_dump()
        response = client.post("/decision/plan", json={"request": data})
        assert response.status_code == 200
        plan = response.json()
        assert plan["tools"] == ([] if mode == "local" or fail_plan else ["history"])
        response = client.post(
            "/decision/evaluate",
            json={"request": data, "analysis": plan, "evidence": {"history": "PRIVATE_HISTORY"}},
        )
        assert response.status_code == 200
        assert response.json()["result"] == expected


@pytest.mark.parametrize("category,content", [("진로/직업", "고민"), ("소비/쇼핑", "투자 고민")])
def test_agent_plan_restricted(monkeypatch, req, category, content):
    from app.services import decision_agent

    req.categories = [category]
    req.content = content
    monkeypatch.setattr(decision_agent, "get_settings", lambda: Settings(local_llm_mode="fallback"))
    monkeypatch.setattr(gemini, "has_api_key", lambda: False)
    with pytest.raises(decision_service.ConsultationError):
        decision_agent.plan(req)


def test_agent_both_fail(monkeypatch, req):
    from app.services import decision_agent

    monkeypatch.setattr(hybrid, "get_settings", lambda: Settings(local_llm_mode="fallback"))
    monkeypatch.setattr(gemini, "has_api_key", lambda: False)

    def fail(*args):
        raise ValueError("test")

    monkeypatch.setattr(hybrid, "local_generate", fail)
    with pytest.raises(decision_service.ConsultationError):
        decision_agent.evaluate("prompt", {"summary": "LOCAL_DEGRADED"}, {}, request=req)
