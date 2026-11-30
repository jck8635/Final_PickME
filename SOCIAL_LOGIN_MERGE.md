# 소셜 로그인 병합 안내

기준: community(1).zip. Login.zip의 OAuth 3종 및 버튼만 통합. 기존 JWT/Redis, 관리자, 커뮤니티, AI, 테스트, Vercel 설정 유지. 기존 문서 JWT_SETUP.md의 소셜 로그인 미포함 설명은 병합 전 기록임.

## 실행 전
1. 기존 backend/.env, .env.dev 등 실제 설정 파일과 ai-server/.env를 새 프로젝트에 복사 (ZIP에는 비밀값 없음). 기존 JWT_SECRET 유지. OAuth 6개 환경변수는 backend/.env.example 참고. FRONTEND_URL은 로컬 http://localhost:5173 (끝 슬래시 없음), 배포는 실제 프론트 HTTPS 주소. 공급자 콘솔에 각각 FRONTEND_URL/api/auth/oauth/google/callback, kakao/callback, naver/callback 등록.
2. Supabase 개발 DB 백업 후 SQL Editor에서 backend/sql/003_social_login.sql 실행. 기존 컬럼/제약조건 있으면 건너뜀. 중복 데이터가 있으면 트랜잭션 실패하므로 먼저 검토. 기존 provider 값은 소문자 google/kakao/naver인지 확인 (기존 대문자 데이터는 중복 여부 검토 후 별도 정규화). 운영 DB는 테스트 후 적용. 기존 user.id PK 유지.
3. Docker Desktop 실행 후 루트에서 `docker compose -f compose.redis.yml up -d`, `docker compose -f compose.redis.yml exec redis redis-cli ping` (PONG). 기존 인증 저장소 오류는 GlobalExceptionHandler에서 RedisConnectionFailureException에 해당함. DB Healthy와 별개.
4. backend에서 기존 dev 프로필로 `./gradlew.bat bootRun` (PowerShell: `$env:SPRING_PROFILES_ACTIVE='dev'`). 기존 설정에 맞게 실행. AI 서버 기존 방식 유지. frontend에서 Node >=22.22.0, `npm ci`, `npm run dev`.

## 설계
- OAuth state는 Redis 10분 TTL, HttpOnly SameSite=Lax 쿠키와 공급자 일치 검증, 일회용 소비. 기존 세션 인증으로 회귀하지 않음.
- 성공 시 기존 TokenService로 refresh 쿠키 발급, 프론트의 기존 restoreToken 흐름이 access token 복원. URL에 토큰 미포함.
- provider + provider_id 복합 UNIQUE. 이메일이 같다고 자동 계정 연결하지 않음. 이메일 누락/충돌 시 @social.invalid 임시 주소 사용 (실제 연락처 아님). 기존 이메일 NOT NULL/UNIQUE 유지. 계정 연결은 별도 기능 필요. 동시 최초 가입 시 DB UNIQUE 충돌로 한 요청 실패할 수 있으며 재로그인 필요.
- 기존 회원의 이메일 자동 갱신 없음. 기존 소셜 계정의 provider/id가 DB에 없는 경우 자동 연결하지 않음.

## 검증
- TSX 구문 파싱 및 YAML 파싱 성공. 기존 파일 비교 및 ZIP 무결성 검사.
- Gradle 테스트 시도: 배포본 다운로드 DNS 실패. npm ci --offline: 캐시 부족 및 Node 버전 미달 경고. 실제 빌드/로그인/DB/Redis 테스트 미완료. SocialLoginTest 추가 (미실행).
- 로컬에서 `./gradlew.bat test`, `npm run build` 실행. 일반 로그인/로그아웃, 관리자, 3종 소셜 최초/재로그인, 이메일 누락, 동일 이메일 다른 공급자, 새로고침, 게시글/댓글 작성자 수정·삭제, Redis 중단, OAuth 취소/잘못된 state를 확인한 뒤 배포.
