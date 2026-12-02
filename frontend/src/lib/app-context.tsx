// 애플리케이션 공유 상태 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
// useState는 입력값과 화면 상태를 보존하며 상태 변경 시 React가 다시 렌더링한다.
// useEffect는 렌더링 이후 외부 시스템과 상태를 동기화하는 데 사용한다.
// 비동기 함수는 외부 요청 등의 완료를 기다리는 흐름을 표현한다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";

import type { ReactNode } from "react";
import { api, ensureToken } from "../api/client";
import type { Member } from "../api/types";

// ─────────────────────────────
// 로그인 상태
// ─────────────────────────────

type AdminSession = {
  username: string;
};

type AuthState = {
  user: Member | null;
  admin: AdminSession | null;
  loading: boolean;

  setUser: (user: Member | null) => void;
  setAdmin: (admin: AdminSession | null) => void;

  refresh: () => Promise<void>;
};

const AuthContext = createContext<AuthState | null>(null);

// 인증 Provider 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUserState] = useState<Member | null>(null);
  const [admin, setAdminState] = useState<AdminSession | null>(null);
  const [loading, setLoading] = useState(true);

  // 일반 회원으로 로그인하면 관리자 표시를 해제합니다.
  const setUser = useCallback((nextUser: Member | null) => {
    setUserState(nextUser);

    if (nextUser) {
      setAdminState(null);
    }
  }, []);

  // 관리자로 로그인하면 일반 회원 표시를 해제합니다.
  const setAdmin = useCallback((nextAdmin: AdminSession | null) => {
    setAdminState(nextAdmin);

    if (nextAdmin) {
      setUserState(null);
    }
  }, []);

  // 일반 회원과 관리자 로그인 상태를 함께 확인합니다.
  const refresh = useCallback(async () => {
    try {
      await ensureToken();
      const [memberResult, adminResult] = await Promise.allSettled([
        api.get<{ user: Member | null }>("/auth/me"),

        api.get<{
          admin: AdminSession | null;
          configured: boolean;
        }>("/admin/auth/me"),
      ]);

      const nextUser =
        memberResult.status === "fulfilled"
          ? memberResult.value.data.user
          : null;

      const nextAdmin =
        adminResult.status === "fulfilled"
          ? adminResult.value.data.admin
          : null;

      setAdminState(nextAdmin);
      setUserState(nextAdmin ? null : nextUser);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const clear = () => { setUserState(null); setAdminState(null); };
    window.addEventListener('pickme-auth-cleared', clear);
    void refresh();
    return () => window.removeEventListener('pickme-auth-cleared', clear);
  }, [refresh]);

  const value = useMemo(
    () => ({
      user,
      admin,
      loading,
      setUser,
      setAdmin,
      refresh,
    }),
    [user, admin, loading, setUser, setAdmin, refresh],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// use 인증 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function useAuth(): AuthState {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error("AuthProvider 안에서 사용하세요.");
  }

  return context;
}

// ─────────────────────────────
// 알림 메시지
// ─────────────────────────────

type Flash = {
  id: number;
  text: string;
};

type FlashState = {
  messages: Flash[];
  flash: (text: string) => void;
  dismiss: (id: number) => void;
};

const FlashContext = createContext<FlashState | null>(null);

// Flash Provider 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function FlashProvider({ children }: { children: ReactNode }) {
  const [messages, setMessages] = useState<Flash[]>([]);
  const nextId = useRef(1);

  const dismiss = useCallback((id: number) => {
    setMessages((list) => list.filter((message) => message.id !== id));
  }, []);

  const flash = useCallback(
    (text: string) => {
      const id = nextId.current++;

      setMessages((list) => [...list.slice(-2), { id, text }]);

      window.setTimeout(() => dismiss(id), 5000);
    },
    [dismiss],
  );

  const value = useMemo(
    () => ({
      messages,
      flash,
      dismiss,
    }),
    [messages, flash, dismiss],
  );

  return (
    <FlashContext.Provider value={value}>{children}</FlashContext.Provider>
  );
}

// use Flash 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function useFlash(): FlashState {
  const context = useContext(FlashContext);

  if (!context) {
    throw new Error("FlashProvider 안에서 사용하세요.");
  }

  return context;
}
