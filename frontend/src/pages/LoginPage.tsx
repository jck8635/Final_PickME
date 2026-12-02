// 로그인 화면 — React 화면 컴포넌트로 사용자 입력과 화면 상태를 관리하고 필요한 API를 호출한다.
// useState는 입력값과 화면 상태를 보존하며 상태 변경 시 React가 다시 렌더링한다.
// useNavigate는 React Router에서 코드로 화면 경로를 변경한다.
// 비동기 함수는 외부 요청 등의 완료를 기다리는 흐름을 표현한다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { api, errorMessage } from '../api/client'
import type { Member } from '../api/types'
import { useAuth, useFlash } from '../lib/app-context'

/** 기존 templates/member/login.html */
// 로그인 화면 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export default function LoginPage() {
  const { user, setUser } = useAuth()
  const { flash } = useFlash()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // 로그인 후 돌아갈 곳 (같은 사이트 경로만 허용)
  const next = params.get('next')
  const target = next && next.startsWith('/') && !next.startsWith('//') ? next : '/'

  if (user && !submitting) return <Navigate to="/mypage" replace />

  async function submit(e: FormEvent) {
    e.preventDefault()
    setSubmitting(true)
    try {
      const res = await api.post<Member>('/auth/login', { email, password })
      setUser({ id: res.data.id, email: res.data.email, nickname: res.data.nickname })
      navigate(target, { replace: true })
    } catch (error) {
      flash(errorMessage(error))
      setSubmitting(false)
    }
  }

  return (
    <div className="pm-page pm-auth-layout">
      <aside className="pm-auth-intro">
        <Link className="pm-wordmark" to="/">
          PickMe AI<span className="pm-brand-dot" aria-hidden="true"></span>
        </Link>
        <p className="pm-eyebrow">WELCOME BACK</p>
        <h2>
          다시 만나 반가워요.
          <br />
          오늘의 고민도 함께해요.
        </h2>
        <p>
          복잡한 생각을 차근차근 정리하고,
          <br />
          나에게 맞는 선택에 한 걸음 더 가까이.
        </p>
        <Link className="pm-text-link" to="/">
          ← 홈으로 돌아가기
        </Link>
      </aside>
      <section className="pm-card pm-auth-card" aria-labelledby="login-title">
        <p className="pm-eyebrow">MY PICKME</p>
        <h1 id="login-title">로그인</h1>
        <p className="pm-muted">나만의 고민과 선택을 이어가세요.</p>
        {params.get('error') === 'oauth' && <p role="alert">소셜 로그인에 실패했습니다. 다시 시도해주세요.</p>}
        <form onSubmit={submit} className="pm-form" noValidate>
          <label htmlFor="email">이메일</label>
          <input
            id="email"
            name="email"
            type="email"
            autoComplete="username"
            maxLength={255}
            placeholder="you@example.com"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
          />
          <label htmlFor="password">비밀번호</label>
          <input
            id="password"
            name="password"
            type="password"
            autoComplete="current-password"
            maxLength={1024}
            placeholder="비밀번호를 입력해주세요"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
          <button className="pm-button pm-button-full" type="submit" disabled={submitting}>
            {submitting ? '로그인 중...' : '로그인'} <span aria-hidden="true">→</span>
          </button>
        </form>
        {/* flexDirection: 'column' 을 넣으면 버튼 두 개가 위아래로 넓게 펴져서 글씨가 안 잘립니다 */}
<div className="pm-social-login" style={{ marginTop: '16px', display: 'flex', flexDirection: 'column', gap: '8px' }}>
          <button
            type="button"
            className="pm-button"
            style={{
              backgroundColor: '#FFFFFF',
              color: '#191919',
              border: '1px solid #DADCE0',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: '8px',
            }}
          onClick={() => {
              window.location.href = "/api/auth/oauth/google"; // 사이트 안의 /api 주소로 보냄 (vite.config.ts가 백엔드 8080으로 대신 전달)
            }}
          >
            <svg width="18" height="18" viewBox="0 0 24 24">
   <path fill="#EA4335" d="M12 5c1.6 0 3 .6 4.1 1.6l3.1-3.1C17.3 1.7 14.8 1 12 1 7.4 1 3.5 3.6 1.6 7.4l3.7 2.8C6.2 7.2 8.9 5 12 5z" />
  <path fill="#4285F4" d="M23.5 12.3c0-.8-.1-1.6-.2-2.3H12v4.5h6.5c-.3 1.5-1.1 2.8-2.4 3.6l3.7 2.9c2.2-2 3.7-5 3.7-8.7z" />
  <path fill="#FBBC05" d="M5.3 14.8c-.2-.8-.4-1.6-.4-2.8s.2-2 .4-2.8L1.6 6.4C.6 8.3 0 10.1 0 12s.6 3.7 1.6 5.6l3.7-2.8z" />
  <path fill="#34A853" d="M12 23c3.2 0 6-1.1 8-3l-3.7-2.9c-1.1.7-2.5 1.2-4.3 1.2-3.1 0-5.8-2.1-6.7-5l-3.7 2.8C3.5 20.4 7.4 23 12 23z" />
  </svg>
            구글로 시작하기
          </button>

          <button
            type="button"
            className="pm-button"
            style={{
              backgroundColor: '#FEE500',
              color: '#191919',
              border: 'none',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: '8px',
            }}
      onClick={() => {
              window.location.href = "/api/auth/oauth/kakao"; // 카카오 로그인 시작 주소
            }}
          >
            <svg width="18" height="18" viewBox="0 0 24 24">
  <path fill="#191919" d="M12 3C6.5 3 2 6.5 2 10.8c0 2.8 1.8 5.2 4.6 6.6-.2.7-.7 2.6-.8 3-.1.5.2.5.4.4.2-.1 2.7-1.8 3.8-2.6.6.1 1.3.1 2 .1 5.5 0 10-3.5 10-7.8S17.5 3 12 3z" />
</svg>
            카카오로 시작하기

          </button>

          {/* 네이버 로그인 시작 주소로 이동시키는 버튼 추가 */}
          <button
            type="button"
            className="pm-button"
            style={{
              backgroundColor: '#03C75A',
              color: '#FFFFFF',
              border: 'none',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: '8px',
            }}
            onClick={() => {
              window.location.href = "/api/auth/oauth/naver"; // 네이버 로그인 시작 주소
            }}
          >
            <span style={{ fontWeight: 800, fontSize: '15px', lineHeight: 1 }}>N</span>
            네이버로 시작하기
          </button>
        </div>
        
        <p className="pm-form-footer">
          아직 계정이 없으신가요? <Link to="/signup">회원가입</Link>
        </p>
      </section>
    </div>
  )
}
