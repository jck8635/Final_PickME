# PickME AI

**AI 기반 고민 상담 및 의사결정 지원 서비스**

PickME는 사용자가 고민을 정리하고, 여러 선택지를 비교하며, 결정 이후의 경험을 기록할 수 있도록 돕는 서비스입니다. AI 상담과 결정 도우미뿐 아니라 다른 사용자와 의견을 나눌 수 있는 커뮤니티를 제공합니다.

기존 Flask 단일 서버 프로젝트를 React, Spring Boot, FastAPI의 3개 서버 구조로 전환하고, JWT·Redis 인증, 소셜 로그인, 고민 기록 기반 유사도 검색 및 관리자 기능을 통합했습니다.

**시연 영상**
https://youtu.be/7MjG4dRCr_Q

## 목차

- [주요 기능](#1-주요-기능)
- [기술 스택](#2-기술-스택)
- [시스템 아키텍처](#3-시스템-아키텍처)
- [프로젝트 구조](#4-프로젝트-구조)
- [설치 및 환경 설정](#5-설치-및-환경-설정)
- [데이터베이스](#6-데이터베이스)
- [소셜 로그인](#7-소셜-로그인)
- [로컬 실행](#8-로컬-실행)
- [인증 및 보안](#9-인증-및-보안)
- [API 요약](#10-api-요약)
- [테스트](#11-테스트)
- [배포](#12-배포)
- [트러블슈팅](#13-트러블슈팅)
- [변경 이력 및 검증 상태](#14-변경-이력-및-검증-상태)

## 1. 주요 기능

| 영역 | 기능 |
| --- | --- |
| 회원 | 회원가입, 로그인, 로그아웃, 닉네임·비밀번호 변경, 사용자 프로필 |
| 소셜 로그인 | Google, Kakao, Naver OAuth 로그인 |
| AI 상담 | 고민 분석, 선택지 추출, 대화형 상담 |
| 결정 도우미 | 역질문, 판단 기준 및 선택지 비교, 프로필 기반 상담, 답변 스타일 변경, 결과 수동 저장 |
| 고민 기록 | 검색, 카테고리 필터, 북마크, 회고 작성·수정, 통계, 삭제 |
| 유사도 검색 / RAG | Gemini 768차원 임베딩, 과거 고민 검색 및 관련 기록 활용 |
| 커뮤니티 | 게시글·댓글 CRUD, 투표, 공감, 검색, 신고, 게시 전 AI 검사 |
| 관리자 | 회원·게시글·신고 관리 및 신고 반려 |

## 2. 기술 스택

| 영역 | 기술 | 역할 |
| --- | --- | --- |
| Frontend | React 19, TypeScript 6, Vite 8, Tailwind CSS 4, Axios | 화면 구성 및 REST API 연동 |
| Backend | Java 21, Spring Boot 4.1.2, Spring Security, Spring Data JPA, Gradle Wrapper | 비즈니스 로직, 인증, DB 접근 |
| AI Server | Python 3.13, FastAPI 0.162.x, Pydantic, Google GenAI, httpx | AI 상담, 결정 도우미, 임베딩 |
| Database | Supabase PostgreSQL, H2(local) | 회원 및 서비스 데이터 저장 |
| Authentication | JWT(HS256), Redis 7, OAuth 2.0 | 인증 세션, 토큰 갱신, 소셜 로그인 |
| Moderation | Ollama 또는 Groq | 커뮤니티 게시 전 검사 |
| Test | JUnit, MockMvc, Spring Boot Test, pytest, Playwright, Ruff | 자동화 테스트 및 품질 검사 |
| Deployment | Docker, Render, Vercel | 백엔드 이미지 및 서비스 배포 구성 |

버전은 프로젝트의 빌드 및 의존성 설정 기준입니다. Node.js는 `22.22.0` 이상이 필요하며 24 LTS를 권장합니다.

## 3. 시스템 아키텍처

```mermaid
flowchart LR
    U[사용자 브라우저] --> F[React / Vite]
    F -->|/api| B[Spring Boot]
    B --> DB[(Supabase PostgreSQL / H2)]
    B --> R[(Redis)]
    B --> A[FastAPI]
    A --> G[Gemini API]
    B --> M[Ollama / Groq]
    B <-->|OAuth 코드 교환 및 사용자 정보| O[Google / Kakao / Naver]
    U <-->|로그인 동의 및 리디렉션| O
```

- 프론트엔드는 `/api`를 통해 Spring Boot에 요청합니다. 로컬에서는 Vite 프록시, 배포에서는 Vercel rewrite를 사용합니다.
- Spring Boot는 회원 인증, DB 접근, 권한 검증 및 서비스 로직을 담당합니다.
- FastAPI는 Spring Boot의 AI 요청을 처리하며 Gemini API를 이용합니다.
- Redis는 인증 세션과 OAuth state를 저장합니다. PostgreSQL 연결 상태와 Redis 연결 상태는 별개입니다.
- 게시 전 검사는 Spring Boot에서 설정된 Ollama 또는 Groq를 호출합니다.

## 4. 프로젝트 구조

```text
Final_PickME/
├── .vscode/
│   ├── tasks.json          # 선택적 배치 실행 작업 (이동 후)
│   ├── launch.json         # 개별/복합 디버그 실행
│   ├── settings.json
│   └── extensions.json
├── backend/
│   ├── src/main/java/com/pickme/
│   │   ├── member/         # 회원, JWT, OAuth, 관리자 인증
│   │   ├── chat/           # AI 상담
│   │   ├── decision/       # 결정 도우미
│   │   ├── history/        # 기록, 회고, 통계, 임베딩, 유사 검색
│   │   ├── community/      # 게시글, 댓글, 신고, 관리자, 검사
│   │   ├── ai/             # AI 서버 연동
│   │   ├── common/         # 공통 오류 처리 등
│   │   └── config/         # 보안 및 서버 설정
│   ├── src/main/resources/ # 프로필별 application YAML
│   ├── src/test/           # Java 테스트
│   ├── sql/                # PostgreSQL 스키마 및 변경 SQL
│   ├── .env.example
│   ├── build.gradle
│   └── Dockerfile
├── ai-server/
│   ├── app/                # FastAPI 라우터, 서비스, 스키마
│   ├── tests/              # pytest 테스트
│   ├── requirements.txt
│   ├── requirements-dev.txt
│   ├── requirements-ml.txt
│   └── .env.example
├── frontend/
│   ├── src/                # React 화면 및 API 연동
│   ├── e2e/                # Playwright 테스트
│   ├── playwright.config.ts
│   ├── vite.config.ts
│   └── vercel.json
├── compose.redis.yml
├── configure_admin.py
├── start-pickme.bat         # 선택적 Windows 배치 실행
└── README.md
```

위 구조는 `tasks.json`을 `.vscode/`로 이동한 상태를 기준으로 합니다. 실제 `.env`, 가상환경, 빌드 결과 및 비밀값은 Git에 포함하지 않습니다.

## 5. 설치 및 환경 설정

### 5.1 사전 설치

JDK 21, Python 3.13, Node.js 22.22 이상, Docker Desktop(Compose v2), Git 및 VS Code를 준비합니다. Ollama를 게시 전 검사에 사용하는 경우 Ollama와 해당 모델도 설치합니다.

### 5.2 의존성 설치 (Windows PowerShell)

프로젝트 루트에서 시작합니다. Gradle은 포함된 Wrapper를 사용하므로 별도 설치가 필요하지 않습니다.

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r ai-server\requirements-dev.txt

cd frontend
npm ci
cd ..
```

기존 `ai-server/.venv`를 사용해도 됩니다. ML/DL 실험용 추가 의존성은 필요한 경우에만 `requirements-ml.txt`로 설치합니다.

### 5.3 환경변수 파일

최초 설정 시에만 예시 파일을 복사합니다. 이미 사용 중인 파일은 덮어쓰지 않습니다.

```powershell
if (!(Test-Path backend/.env)) { Copy-Item backend/.env.example backend/.env }
if (!(Test-Path ai-server/.env)) { Copy-Item ai-server/.env.example ai-server/.env }
```

`backend/.env` (개발용 PostgreSQL 예시):

```dotenv
SPRING_PROFILES_ACTIVE=dev
AI_SERVER_URL=http://localhost:8000
CORS_ALLOWED_ORIGINS=http://localhost:5173
FRONTEND_URL=http://localhost:5173
REDIS_URL=redis://localhost:6379
JWT_SECRET=
AUTH_COOKIE_SECURE=false

GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
KAKAO_CLIENT_ID=
KAKAO_CLIENT_SECRET=
NAVER_CLIENT_ID=
NAVER_CLIENT_SECRET=

COMMUNITY_MODERATION_PROVIDER=ollama
COMMUNITY_OLLAMA_URL=http://localhost:11434
COMMUNITY_MODERATION_MODEL=gemma4:e2b
COMMUNITY_MODERATION_TIMEOUT_SECONDS=45
# Groq 사용 시 COMMUNITY_MODERATION_PROVIDER=groq 및 GROQ_API_KEY 설정
```

`backend/.env.dev` (dev 프로필에서 필수):

```dotenv
DEV_DB_URL=jdbc:postgresql://DB_HOST:5432/DB_NAME?sslmode=require
DEV_DB_USERNAME=DB_USER
DEV_DB_PASSWORD=DB_PASSWORD
```

`ai-server/.env`:

```dotenv
GEMINI_API_KEY=
GEMINI_MODEL=gemini-3.8-flash
GEMINI_DECISION_MODELS=gemini-flash-lite-latest,gemini-flash-latest
```

모델 이름은 기존 설정 예시 기준이며 실제 API 계정에서 사용 가능한 모델인지 확인합니다. 유사도 검색의 query embedding 구현은 프로세스 환경변수 `GEMINI_API_KEY`를 직접 읽으므로 AI 서버 실행 시에도 해당 변수가 전달되어야 합니다(아래 실행 방법 참고).

JWT 비밀키가 없다면 PowerShell에서 생성합니다. 기존 정상 키가 있으면 유지합니다.

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
[Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+','-').Replace('/','_')
```

출력된 값을 `JWT_SECRET`에 저장합니다. 실제 비밀키, API 키, DB 비밀번호는 커밋하거나 공유하지 않습니다.

### 5.4 관리자 및 게시 전 검사

관리자 계정이 필요한 경우 프로젝트 루트에서 `python configure_admin.py`를 실행합니다. 로컬 설정은 `backend/admin-local.properties`에 저장되며 Git에서 제외합니다. 배포에서는 `ADMIN_USERNAME`, `ADMIN_PASSWORD_HASH`를 비밀 환경변수로 설정합니다.

Ollama 사용 시 서버를 실행하고 설정된 모델이 설치되어 있는지 `ollama list`로 확인합니다. 예시 모델은 현재 로컬 설정 기준이며 설치 가능한 모델을 선택합니다. Groq 사용 시 API 키와 지원 모델을 설정합니다. 검사 서버가 응답하지 않으면 게시글 등록이 차단될 수 있습니다.

## 6. 데이터베이스

| 프로필 | DB | 설정 및 스키마 정책 |
| --- | --- | --- |
| local | H2 파일 DB | `backend/data/`, Hibernate update |
| dev | 개발용 PostgreSQL | `.env` + `.env.dev`, `DEV_DB_*`, validate |
| prod | 운영 PostgreSQL | `.env` 또는 배포 환경변수, `DB_*`, validate |
| test | H2 메모리 DB | 테스트 리소스 설정, create-drop, 테스트 Redis |

`dev`와 `prod`는 DB 스키마를 자동으로 변경하지 않습니다. `local`은 기본 프로필이지만 PostgreSQL 전용 기능까지 동일하게 동작한다고 보장하지 않습니다. 회귀 테스트는 운영 DB가 아닌 격리된 개발/테스트 DB를 사용합니다.

| SQL 파일 | 목적 |
| --- | --- |
| `backend/sql/001_post_reports.sql` | 빈 DB 초기 테이블 생성 (기존 DB에 재실행 금지) |
| `backend/sql/002_community_feed_indexes.sql` | 커뮤니티 목록 조회 인덱스 |
| `backend/sql/003_social_login.sql` | provider, provider_id 컬럼 및 복합 UNIQUE 추가 |

기존 Supabase DB에는 백업 후 누락된 변경만 적용합니다. 초기 SQL만으로 현재 상담·임베딩 등 전체 스키마가 재현되는지는 별도 검증이 필요합니다. 기존 개발 DB의 추가 테이블, 컬럼 및 함수도 확인해야 합니다.

소셜 로그인은 기존 `user.id` PK를 유지하며 `(provider, provider_id)`에 UNIQUE 제약을 적용합니다. 공급자 값은 `google`, `kakao`, `naver` 소문자입니다. 기존 중복 데이터가 있으면 제약 적용 전 검토합니다.

## 7. 소셜 로그인

| 공급자 | 개발자 콘솔 | 필요한 값 |
| --- | --- | --- |
| Google | [Google Cloud](https://console.cloud.google.com/) | Client ID, Client Secret |
| Kakao | [Kakao Developers](https://developers.kakao.com/) | REST API 키, Client Secret(활성화 시) |
| Naver | [Naver Developers](https://developers.naver.com/) | Client ID, Client Secret |

로컬 프론트 주소는 `http://localhost:5173`입니다. 각 콘솔에 다음 콜백을 등록합니다.

```text
http://localhost:5173/api/auth/oauth/google/callback
http://localhost:5173/api/auth/oauth/kakao/callback
http://localhost:5173/api/auth/oauth/naver/callback
```

Google은 웹 애플리케이션 OAuth 클라이언트와 필요한 테스트 사용자, Kakao는 로그인 활성화 및 닉네임 동의항목, Naver는 PC 웹 환경과 별명 제공 항목을 설정합니다. 공급자 정책에 따라 테스트 계정 및 검수가 필요할 수 있습니다.

이메일 누락 또는 기존 이메일 충돌 시 `@social.invalid` 임시 이메일을 사용합니다. 이는 실제 연락처가 아니며 이메일이 같다는 이유로 다른 공급자의 계정을 자동 연결하지 않습니다. 개발용 OAuth 앱과 운영용 앱의 식별자가 달라질 수 있으므로 팀에서 운영 앱을 통일합니다.

## 8. 로컬 실행

### 8.1 VS Code 전체 실행 (Windows, 권장)

기존 `.vscode/launch.json`의 복합 실행 구성인 `전체 실행 (Spring + FastAPI + React)`를 사용합니다. 이 방식은 `tasks.json` 및 `start-pickme.bat`와 독립적으로 동작하며 Redis는 먼저 실행해야 합니다.

**1. Docker Desktop 및 Redis 실행**

Docker Desktop을 실행하고 엔진이 준비되면 프로젝트 루트의 PowerShell에서 다음 명령어를 실행합니다.

```powershell
docker compose -f compose.redis.yml up -d
docker compose -f compose.redis.yml exec redis redis-cli ping
```

`PONG` 응답을 확인합니다.

**2. VS Code 전체 실행**

1. VS Code에서 프로젝트 최상위 폴더를 엽니다.
2. Java 및 Python Debugger 확장과 프로젝트 의존성이 설치되어 있는지 확인합니다.
3. Python 인터프리터를 프로젝트의 가상환경으로 선택합니다.
4. `Ctrl + Shift + D`를 눌러 실행 및 디버그 화면을 엽니다.
5. `전체 실행 (Spring + FastAPI + React)`를 선택합니다.
6. 초록색 실행 버튼을 클릭합니다.
7. 각 서버의 정상 구동 로그를 확인하고 http://localhost:5173 에 접속합니다.

| 실행 구성 | 포트 |
| --- | --- |
| 1) Spring Boot (8080) | 8080 |
| 2) FastAPI (8000) | 8000 |
| 3) React (5173) | 5173 |

FastAPI 디버그 구성은 `ai-server/.env`를 `envFile`로 읽습니다. 백엔드의 실행 프로필과 DB 연결 설정은 기존 환경을 따르므로 회귀 테스트 전 개발 DB 연결 여부를 확인합니다.

**3. 종료 및 재실행**

VS Code의 디버그 중지 버튼으로 복합 실행을 종료합니다. 기존 `launch.json`에는 `stopAll: true`가 설정되어 있습니다. Redis는 별도로 실행되므로 필요할 때만 프로젝트 루트에서 다음 명령어로 중지합니다.

```powershell
docker compose -f compose.redis.yml stop
```

재실행 전 기존 서버가 종료되었는지 확인하여 포트 충돌을 방지합니다.

**참고: 배치 파일 실행 (선택 사항)**

`start-pickme.bat`는 프로젝트 루트에 유지하며, 이동 및 수정한 `.vscode/tasks.json`을 적용한 경우 `Ctrl + Shift + B`로 호출할 수 있습니다. 직접 실행하려면 프로젝트 루트에서 `.\start-pickme.bat`를 실행합니다. 이 방식은 기존 VS Code 디버그 실행과 별개이며 실제 Windows 실행 검증이 완료되지 않았으므로 기본 실행 방법으로 사용하지 않습니다. 배치 파일에서 AI 서버를 실행할 경우 `--env-file .env` 옵션 또는 프로세스 환경변수 설정도 확인해야 합니다.

### 8.2 개별 실행 (Windows PowerShell)

Redis (프로젝트 루트):

```powershell
docker compose -f compose.redis.yml up -d
docker compose -f compose.redis.yml exec redis redis-cli ping
```

Backend (새 터미널, 프로젝트 루트 기준):

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE='dev'
.\gradlew.bat bootRun
```

AI Server (새 터미널, 프로젝트 루트 기준):

```powershell
cd ai-server
$env:PYTHONUTF8='1'
..\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --port 8000 --env-file .env
```

`ai-server/.venv`를 사용한다면 Python 경로를 `.\.venv\Scripts\python.exe`로 변경합니다.

Frontend (새 터미널, 프로젝트 루트 기준):

```powershell
cd frontend
npm run dev
```

### 8.3 접속 및 상태 확인

| 서비스 | 주소 / 명령 |
| --- | --- |
| Frontend | http://localhost:5173 |
| Backend API 상태 | http://localhost:8080/api/health |
| Spring Actuator | http://localhost:8080/actuator/health |
| AI Server 상태 | http://localhost:8000/health |
| FastAPI Swagger | http://localhost:8000/docs |
| Redis | `docker compose -f compose.redis.yml exec redis redis-cli ping` |

권장 VS Code 복합 실행 방식에서는 Redis를 먼저 별도로 실행합니다. Redis를 중지하려면 프로젝트 루트에서 `docker compose -f compose.redis.yml stop`을 실행합니다. 볼륨 삭제 옵션은 인증 데이터가 사라질 수 있으므로 사용하지 않습니다.

## 9. 인증 및 보안

- Access Token: HS256 JWT, 15분 만료, 프론트 메모리 보관. 서명, 발급자, 대상, 만료 및 Redis 세션 검증.
- Refresh Token: 7일 절대 만료, HttpOnly·SameSite=Lax 쿠키(`PICKME_REFRESH`), Redis에는 난수 해시 저장. 갱신 시 원자적 회전 및 재사용 감지.
- OAuth state: Redis 10분 TTL, 브라우저 쿠키 및 공급자 일치 확인, 일회용 소비. 로그인 성공 후 기존 JWT 발급 흐름 사용.
- CSRF: 기존 XSRF-TOKEN 쿠키 및 X-XSRF-TOKEN 헤더 방식 유지.
- 비밀번호: 신규 회원 BCrypt, 기존 Werkzeug 해시 호환. 비밀번호 변경·회원 삭제 시 기존 인증 무효화.
- 로그인 제한: 계정 5회/15분, IP 50회/15분. 운영 프록시 신뢰 범위 검증 필요.
- 권한: 본인 고민 기록 및 게시글·댓글 작성자 권한 검증, 관리자 API 권한 분리.
- Redis 장애 시 인증을 우회하지 않습니다. 운영 Redis는 인증/TLS, 접근 제한, 영속성 및 noeviction 정책을 적용합니다.

**prod 프로필은 `AUTH_COOKIE_SECURE=true`가 필수입니다.** 로컬 HTTP 테스트는 dev/local과 `false`를 사용하고 운영에서는 HTTPS를 사용합니다. 토큰이나 비밀값을 로그 및 테스트 캡처에 노출하지 않습니다.

## 10. API 요약

다음 경로는 Spring Boot 기준입니다. 모든 경로 앞에 `/api`가 붙습니다.

| 기능 | 메서드 및 경로 |
| --- | --- |
| 회원 인증 | `POST /auth/signup`, `/auth/login`, `/auth/refresh`, `/auth/logout`; `GET /auth/me` |
| 소셜 로그인 | `GET /auth/oauth/{provider}`, `/auth/oauth/{provider}/callback` |
| 회원 설정 | `PATCH /members/me/nickname`, `/members/me/password`; `GET/PUT /users/me/profile` |
| AI 상담 | `POST /chat` |
| 결정 도우미 | `POST /decisions/consult`, `/questions`, `/restyle`, `/save` (각각 `/decisions` 하위); `GET /decisions/popular` |
| 고민 기록 | `GET /history`, `/history/page`, `/history/{id}`, `/history/stats`; `DELETE /history`, `/history/{id}` |
| 북마크·회고 | `POST /history/{id}/bookmark`; `PUT /history/{id}/retrospective` |
| 임베딩·유사 검색 | `POST /history/{id}/embedding`, `/history/embedding/batch`, `/history/similar` |
| 게시글 | `GET/POST /community/posts`; `GET/PUT/DELETE /community/posts/{postId}`; `GET /community/updates` |
| 투표·공감 | `POST /community/posts/{postId}/votes/{optionId}`, `/community/posts/{postId}/like`; `DELETE /community/posts/{postId}/votes` |
| 댓글 | `POST /community/posts/{postId}/comments`; `PUT/DELETE /community/posts/{postId}/comments/{commentId}` |
| 신고 | `GET /community/reporting`; `POST /community/posts/{id}/reports` |
| 관리자 인증 | `GET /admin/auth/me`; `POST /admin/auth/login`, `/admin/auth/logout` |
| 관리자 관리 | `GET /admin/overview`, `/admin/members`, `/admin/posts`, `/admin/posts/{id}`, `/admin/reports`; `DELETE /admin/members/{id}`, `/admin/posts/{id}`; `PATCH /admin/reports/{id}/reject` |

FastAPI 내부 API: `GET /health`, `POST /chat`, `/decision/consult`, `/decision/questions`, `/decision/plan`, `/decision/evaluate`, `/embedding`, `/history/query-embedding`, `/history/rag/rank`, `/history/rag/summary`. 상세 요청·응답 스키마는 FastAPI `/docs`와 각 Controller/Router를 참고합니다.

## 11. 테스트

### 11.1 자동화 테스트 실행

Backend: 테스트 전 Redis를 준비합니다. 기본 테스트 Redis DB는 15번이며 운영 Redis를 사용하지 않습니다. 가능하면 전용 테스트 인스턴스를 사용합니다.

```powershell
cd backend
.\gradlew.bat test
```

AI Server (프로젝트 루트 기준):

```powershell
cd ai-server
..\.venv\Scripts\python.exe -m pytest -q
..\.venv\Scripts\python.exe -m ruff check app tests
```

Frontend (프로젝트 루트 기준):

```powershell
cd frontend
npm run build
npx playwright install chromium
```

Playwright는 실행 중인 로컬 서버(`http://localhost:5173`)를 대상으로 합니다. 개발 DB가 실제로 연결되었는지 확인하고 전용 테스트 회원 두 명 및 관리자 계정을 준비한 뒤 다음 변수를 설정합니다.

```powershell
$env:E2E_TEST_DB_CONFIRMED='yes'
$env:E2E_EMAIL='테스트회원A 이메일'
$env:E2E_PASSWORD='테스트회원A 비밀번호'
$env:E2E_EMAIL_B='테스트회원B 이메일'
$env:E2E_PASSWORD_B='테스트회원B 비밀번호'
$env:E2E_ADMIN_USERNAME='테스트 관리자 아이디'
$env:E2E_ADMIN_PASSWORD='테스트 관리자 비밀번호'
npx playwright test
npx playwright show-report
```

AI 관련 선택 테스트는 각 spec의 `E2E_AI` 조건을 확인합니다. 현재 `playwright.config.ts`에는 `global-setup.ts`가 연결되어 있지 않으므로 자동 환경 확인을 신뢰하지 말고 직접 DB를 확인해야 합니다. 테스트는 데이터 생성·수정·삭제를 포함합니다.

### 11.2 회귀 테스트 체크리스트

- [ ] 일반 회원가입, 로그인, 새로고침, 로그아웃, 재로그인
- [ ] Google/Kakao/Naver 최초 로그인 및 동일 계정 재로그인 시 중복 가입 방지
- [ ] 이메일 누락 및 동일 이메일의 다른 공급자 계정 처리, OAuth 취소 및 잘못된 state 거부
- [ ] 토큰 만료·변조·재사용, CSRF 누락, Redis 중단 시 인증 거부
- [ ] 비밀번호 변경 후 다른 기기 인증 무효화
- [ ] AI 상담, 역질문, 프로필 상담, 스타일 변경, 결과 수동 저장
- [ ] 고민 기록 검색·필터·북마크·회고·통계·삭제, 다른 회원 기록 접근 차단
- [ ] 임베딩 생성·재시도, 유사 검색 및 RAG
- [ ] 게시글·댓글 작성·수정·삭제, 작성자 권한, 투표·공감·신고
- [ ] 게시 전 AI 검사 정상/차단/장애 처리
- [ ] 관리자 로그인, 회원·게시글·신고 관리, 일반 회원 관리자 접근 거부
- [ ] 프론트 빌드, 서버 상태 확인, 배포 환경 스모크 테스트

테스트 결과는 실제 실행 후 기록합니다. 체크리스트는 통과 결과를 의미하지 않습니다.

## 12. 배포

현재 소스에는 Spring Boot Dockerfile 및 Vercel `/api` rewrite 설정이 포함되어 있습니다. 기존 Render 백엔드 URL은 `frontend/vercel.json`에서 확인할 수 있습니다. 배포 주소 변경 시 rewrite를 갱신합니다.

| 구성 | 배포 방향 |
| --- | --- |
| Frontend | Vercel, `npm run build`, Vite `dist` |
| Backend | Render Docker 서비스, Java 21, prod 프로필 |
| AI Server | Render Python 서비스, `requirements.txt`, `uvicorn app.main:app --host 0.0.0.0 --port $PORT` |
| DB | Supabase PostgreSQL, 운영 스키마 검증 |
| Redis | 운영용 Redis 별도 구성, 백엔드 `REDIS_URL` 연결 |

운영 환경변수는 서비스별 비밀 설정에 입력합니다. Backend는 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_URL`, `JWT_SECRET`, `AI_SERVER_URL`, `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS`, OAuth 키, 관리자 및 게시 전 검사 설정을 확인합니다. `SPRING_PROFILES_ACTIVE=prod`, `AUTH_COOKIE_SECURE=true`를 사용합니다. AI Server에는 Gemini 키를 설정합니다.

운영 OAuth 콜백은 실제 프론트 HTTPS 주소에 `/api/auth/oauth/{provider}/callback`을 붙여 등록합니다. 로컬 Ollama 주소는 원격 Render에서 접근할 수 없으므로 접근 가능한 검사 서비스 또는 Groq를 설정합니다. 운영 DB 변경은 백업 및 개발 환경 검증 후 진행합니다.

## 13. 트러블슈팅

| 증상 | 확인 및 해결 |
| --- | --- |
| 인증 저장소에 연결할 수 없음 | DB Healthy와 별개로 Docker, Redis PONG, REDIS_URL 확인 |
| Docker API / npipe 연결 실패 | Docker Desktop 실행 및 Linux 엔진 준비 확인 |
| JWT_SECRET 오류 | Base64URL 형식의 32바이트 이상 난수 키 설정 |
| Production requires secure cookies | prod에서 AUTH_COOKIE_SECURE=true 유지; 로컬은 dev 권장 |
| MVC 파라미터 이름 오류 | `@PathVariable("provider")`, `@RequestParam(name="code")` 등 명시 및 Gradle `-parameters` 확인; `gradlew.bat clean bootRun` |
| OAuth redirect 오류 | FRONTEND_URL, 공급자 콘솔 콜백 주소, Vite/Vercel 프록시 일치 확인 |
| OAuth 로그인 실패 | Client ID/Secret, 테스트 계정, 동의항목, Redis state 및 쿠키 확인 |
| DB 스키마 검증 실패 | 프로필, DB 연결 대상, 누락된 테이블/컬럼 및 SQL 적용 여부 확인 |
| 게시 전 검사 실패 | Ollama 실행/모델 또는 Groq API 키, 타임아웃 및 서버 로그 확인 |
| AI 상담/유사 검색 실패 | AI 서버 상태, Gemini 키·모델·쿼터, 프로세스 환경변수 확인 |
| 포트 충돌 | 기존 서버 종료 후 5173/8080/8000/6379 확인 |
| Python 가상환경 오류 | 루트 `.venv` 또는 `ai-server/.venv` 생성 및 의존성 설치 |

## 14. 변경 이력 및 검증 상태

- Flask 단일 서버에서 Spring Boot + FastAPI + React 구조로 전환. 기존 비밀번호 해시 호환, 고민 기록 사용자 격리 및 카테고리 처리 개선.
- 결정 도우미 역질문, 프로필 상담 및 수동 저장 통합. 저장 후 임베딩 요청 및 실패 시 동기화 재시도.
- 커뮤니티 신고, 관리자, 게시 전 검사 및 작성자 권한 기능 통합.
- 세션 인증에서 JWT + Redis 인증으로 전환. 기존 JSESSIONID는 인증에 사용하지 않음.
- Google/Kakao/Naver OAuth를 기존 인증 구조에 통합하고 공급자별 식별자 기반 회원 관리 적용.
- Windows 실행 안내: 기존 `launch.json` 복합 실행(Ctrl + Shift + D)을 기본으로 유지하고 Redis 사전 실행 및 PONG 확인 절차를 명시. 배치 파일 및 `.vscode/tasks.json` 방식은 선택 사항으로 분리.

기존 병합 문서에는 구문 검사 성공 및 의존성 다운로드/실행 환경 문제로 전체 테스트를 완료하지 못한 기록이 있습니다. 사용자 로컬에서 Google 및 Kakao 로그인 성공을 확인했으며, Naver 로그인 및 전체 회귀 테스트 결과는 별도 확인이 필요합니다. 본 README 작성 과정에서는 빌드, Windows 배치 실행, 실제 DB 및 외부 API 테스트를 수행하지 않았습니다.

개발 기간, 팀원별 역할 및 실제 배포 검증 결과는 확정된 자료에 맞춰 추가합니다.


## Local LLM 및 Hybrid AI

### 주요 기능

- Gemini API 우선 사용 및 장애 발생 시 Local LLM Fallback
- Ollama 기반 Gemma 4(gemma4:e2b) 모델 활용
- Cloudflare Tunnel 기반 외부 연결
- Cloudflare Access Service Token 및 Bearer Token 이중 인증
- Cold Start 및 Warm Start 요청 제한 시간 분리
- 동시 추론 요청 제한 및 HTTP 429 응답
- 10분 유휴 후 모델 자동 해제
- Windows 작업 스케줄러 기반 Gateway 자동 실행
- Gateway 비정상 종료 감지 및 자동 복구
- 로컬 LLM 전달 데이터 최소화

### 환경변수

| 환경변수 | 설명 |
|---|---|
| LOCAL_LLM_MODE | off / fallback / local |
| LOCAL_LLM_URL | Gateway 주소 |
| LOCAL_LLM_TOKEN | Gateway 인증 토큰 |
| LOCAL_LLM_TIMEOUT_S | Gateway 요청 제한 시간 |
| LOCAL_LLM_CF_CLIENT_ID | Cloudflare 서비스 인증 ID |
| LOCAL_LLM_CF_CLIENT_SECRET | Cloudflare 서비스 인증 비밀값 |

실제 인증 정보는 환경변수로 관리하며 GitHub에 포함하지 않는다.

### 장애 대응 및 운영 설정

| 항목 | 설정 |
|---|---:|
| Cold Start 읽기 제한 | 100초 |
| Warm Start 읽기 제한 | 35초 |
| AI Server Gateway 요청 제한 | 110초 |
| Spring Boot AI Client 읽기 제한 | 150초 |
| 모델 유휴 유지 시간 | 10분 |
| Windows 로그인 후 실행 지연 | 30초 |
| Gateway 재실행 대기 | 15초 |

위 시간은 개별 요청 제한 설정이며 전체 요청의 절대 마감 시간을 보장하지 않는다.

### LLM 비교 실험

Gemma 2, Gemma 4, Qwen3 1.7B, Qwen3 4B 및 Gemini를 대상으로 응답 시간, 응답 완료 여부, 한국어 응답 여부 및 자동 검증 기준 충족 여부를 비교하였다.

실험 코드: `ai-server/experiments/llm/`

실험 의존성: `ai-server/requirements-llm.txt`

원본 응답 및 환경정보는 보안을 위해 저장소에서 제외한다.

### 최종 로컬 테스트 결과

2026년 12월 8일 기준

| 테스트 | 성공 | 실패 |
|---|---:|---:|
| Backend | 72 | 0 |
| AI Server | 63 | 0 |
| Playwright E2E | 41 | 0 |
| LLM 장애 대응 실험 | 10 | 0 |
| **합계** | **186** | **0** |

각 테스트의 최종 성공 결과를 합산한 수치이며, 장애 대응 실험에는 모의 장애 테스트가 포함된다.

추가 검증 결과:

- Frontend Production Build 성공
- Cloudflare 외부 Gateway HTTP 200
- Gateway 강제 종료 후 자동 복구 성공
- Windows 재부팅 및 로그인 후 자동 실행 성공
- 재부팅 후 Cold Start 응답 시간 53.382초

### 운영상 제약

Local LLM Fallback은 소비/쇼핑, 음식/식사, 여행/여가 카테고리를 대상으로 적용한다. 지원 범위 밖의 요청 및 위험 키워드 감지 요청은 기존 Gemini 처리 경로를 사용한다.

로컬 PC가 종료되거나 Gateway에 연결할 수 없는 경우 Local LLM Fallback을 사용할 수 없다. 현재 자동 실행 방식은 Windows 사용자 로그인이 필요하다.

Gateway 관리 스크립트는 현재 개발 PC 경로를 기준으로 작성되었으므로 다른 환경에서는 경로 설정을 변경해야 한다.
