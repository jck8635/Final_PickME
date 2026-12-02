// 애플리케이션 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
// useEffect는 렌더링 이후 외부 시스템과 상태를 동기화하는 데 사용한다.
import { useEffect } from "react";
import type { ReactNode } from "react";
import { Link, Navigate, Route, Routes, useLocation } from "react-router";

import Layout from "./components/Layout";
import { useAuth, useFlash } from "./lib/app-context";

import AdminPage from "./pages/AdminPage";
import AdminLoginPage from "./pages/AdminLoginPage";
import ChatPage from "./pages/ChatPage";
import CommunityDetailPage from "./pages/CommunityDetailPage";
import CommunityPage from "./pages/CommunityPage";
import DecisionPage from "./pages/DecisionPage";
import HistoryPage from "./pages/HistoryPage";
import HomePage from "./pages/HomePage";
import LoginPage from "./pages/LoginPage";
import MyPage from "./pages/MyPage";
import SignupPage from "./pages/SignupPage";

// 필수 조건 확인 인증 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
function RequireAuth({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  const { flash } = useFlash();
  const location = useLocation();

  useEffect(() => {
    if (!loading && !user) {
      flash("로그인이 필요합니다.");
    }
  }, [loading, user, flash]);

  if (loading) return null;

  if (!user) {
    return (
      <Navigate
        to={`/login?next=${encodeURIComponent(location.pathname)}`}
        replace
      />
    );
  }

  return children;
}

// Not Found 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
function NotFound() {
  return (
    <section className="hero">
      <h1>페이지를 찾을 수 없어요</h1>
      <p>
        <Link to="/">홈으로 돌아가기</Link>
      </p>
    </section>
  );
}

// 애플리케이션 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export default function App() {
  return (
    <Routes>
      <Route path="/admin/login" element={<AdminLoginPage />} />
      <Route path="/admin" element={<AdminPage />} />

      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="chat" element={<ChatPage />} />
        <Route path="decision" element={<DecisionPage />} />
        <Route path="history" element={<HistoryPage />} />
        <Route path="community" element={<CommunityPage />} />
        <Route
          path="community/posts/:postId"
          element={<CommunityDetailPage />}
        />
        <Route path="login" element={<LoginPage />} />
        <Route path="signup" element={<SignupPage />} />
        <Route
          path="mypage"
          element={
            <RequireAuth>
              <MyPage />
            </RequireAuth>
          }
        />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}
