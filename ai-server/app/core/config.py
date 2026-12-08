# 설정 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict


# Settings 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=Path(__file__).resolve().parents[2] / ".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    gemini_api_key: str = ""
    # AI 상담(채팅) 모델
    gemini_model: str = "gemini-3.8-flash"
    # 결정 도우미: 가벼운 모델부터 순서대로 시도 (쉼표 구분)
    gemini_decision_models: str = "gemini-flash-lite-latest,gemini-flash-latest"
    gemini_timeout_ms: int = 20_000
    # Opt-in; existing behavior remains the default.
    local_llm_mode: str = "off"  # off / fallback / local
    local_llm_url: str = "http://127.0.0.1:8765"
    local_llm_token: str = ""
    local_llm_timeout_s: float = 110.0
    local_llm_cf_client_id: str = ""
    local_llm_cf_client_secret: str = ""

    # 상담 models 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
    @property
    def chat_models(self) -> list[str]:
        # 채팅 모델이 혼잡(503 등)하면 결정 도우미용 가벼운 모델로 넘어갑니다.
        return list(dict.fromkeys([self.gemini_model, *self.decision_models]))

    # 결정 models 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
    @property
    def decision_models(self) -> list[str]:
        models = [m.strip() for m in self.gemini_decision_models.split(",") if m.strip()]
        # 채팅 모델을 마지막 예비 모델로 둡니다.
        if self.gemini_model not in models:
            models.append(self.gemini_model)
        return models


# 조회 settings 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
@lru_cache
def get_settings() -> Settings:
    return Settings()
