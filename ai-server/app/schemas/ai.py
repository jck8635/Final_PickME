# ai — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
# Pydantic BaseModel은 입력과 출력의 구조 및 타입을 검증한다.
from pydantic import BaseModel, Field


# 상담 요청 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class ChatRequest(BaseModel):
    message: str = ""
    tone: str = "empathy"


# Parsed 결정 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class ParsedDecision(BaseModel):
    title: str
    category: str
    options: list[str]


# 상담 응답 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class ChatResponse(BaseModel):
    reply: str
    parsed_data: ParsedDecision | None = None
    is_crisis: bool = False



# 결정 선택지 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class DecisionOption(BaseModel):
    title: str = Field(max_length=200)
    note: str = Field(default="", max_length=500)
    
    # 마이페이지 사용자 정보 양식
# 백엔드가 DB 에서 읽어 보내는 값  입력안한 항목은 None
# 사용자 프로필 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class UserProfile(BaseModel):
    region: str | None = None
    occupation: str | None = None
    mbti : str | None = None 
    interests : list[str] | None = None
    dislikedFoods: list[str] | None= None
    bio : str | None=None



# 결정 요청 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class DecisionRequest(BaseModel):
    categories: list[str] = Field(default_factory=list, max_length=10)
    style: str = "objective"
    title: str = Field(default="", max_length=200)
    content: str = Field(max_length=5000)
    conditions: str = Field(default="", max_length=1000)
    options: list[DecisionOption] = Field(default_factory=list, max_length=5)
    criteria: str = Field(default="", max_length=1000)
    # 추가비로그인이면 None
    user_profile: UserProfile | None = None

    
# 에이전트 Planning 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class AgentPlanning(BaseModel):
    request: DecisionRequest


# 에이전트 Evaluation 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class AgentEvaluation(BaseModel):
    request: DecisionRequest
    analysis: dict
    evidence: dict


# 결정 응답 처리 단위. 호출부와 구현을 분리해 재사용하거나 검증할 수 있다.
class DecisionResponse(BaseModel):
    result: str
