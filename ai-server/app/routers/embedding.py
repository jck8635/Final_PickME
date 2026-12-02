# 임베딩 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
# Pydantic BaseModel은 입력과 출력의 구조 및 타입을 검증한다.
# FastAPI APIRouter는 관련 HTTP 경로를 묶어 애플리케이션에 등록한다.
# try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
"""결정 기록 임베딩 API."""

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field

from app.services.embedding_service import create_embedding, create_query_embedding

router = APIRouter(prefix="/history", tags=["history-ai"])


# Query 임베딩 요청 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class QueryEmbeddingRequest(BaseModel):
    text: str = Field(min_length=1, max_length=5000)


# query 임베딩 처리 단위. 입력: request. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@router.post("/history/query-embedding")
def query_embedding(request: QueryEmbeddingRequest):
    vector = create_query_embedding(request.text)

    return {
        "model": "gemini-embedding-001",
        "dimension": len(vector),
        "embedding": vector,
    }


# 임베딩 요청 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class EmbeddingRequest(BaseModel):
    text: str = Field(min_length=1, max_length=10000)


# 임베딩 응답 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class EmbeddingResponse(BaseModel):
    model: str
    dimension: int
    embedding: list[float]


# 생성 임베딩 처리 단위. 입력: req. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@router.post("/embedding", response_model=EmbeddingResponse)
def generate_embedding(req: EmbeddingRequest):
    try:
        vector = create_embedding(req.text)
        return EmbeddingResponse(
            model="gemini-embedding-001",
            dimension=len(vector),
            embedding=vector,
        )
    except ValueError as error:
        raise HTTPException(status_code=400, detail=str(error)) from None
    except Exception:
        raise HTTPException(
            status_code=503,
            detail="임베딩 생성에 실패했습니다.",
        ) from None
