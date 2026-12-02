# 테스트 상태 확인 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
from fastapi.testclient import TestClient

from app.main import app


# 테스트 상태 확인 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
def test_health():
    res = TestClient(app).get("/health")
    assert res.status_code == 200
    assert res.json()["status"] == "ok"
