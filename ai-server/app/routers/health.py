# 상태 확인 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
# FastAPI APIRouter는 관련 HTTP 경로를 묶어 애플리케이션에 등록한다.
from fastapi import APIRouter

router = APIRouter(tags=["health"])


# 상태 확인 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@router.get("/health")
def health() -> dict[str, str]:
    return {"service": "pickme-ai", "status": "ok"}
