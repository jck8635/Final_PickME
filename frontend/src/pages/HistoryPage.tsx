// 고민 기록 화면 — React 화면 컴포넌트로 사용자 입력과 화면 상태를 관리하고 필요한 API를 호출한다.
// useState는 입력값과 화면 상태를 보존하며 상태 변경 시 React가 다시 렌더링한다.
// useEffect는 렌더링 이후 외부 시스템과 상태를 동기화하는 데 사용한다.
// flex-wrap은 공간 부족 시 요소를 다음 줄로 이동할 수 있게 한다.
// 비동기 함수는 외부 요청 등의 완료를 기다리는 흐름을 표현한다.
// try/except 또는 try/catch는 실패 가능성이 있는 처리와 예외 대응을 분리한다.
import { useCallback, useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { History, Info, Scale, Search, Star, X } from "lucide-react";
import { api, errorMessage } from "../api/client";
import type { HistoryItem } from "../api/types";
import { useAuth, useFlash } from "../lib/app-context";
import { formatDateTime } from "../lib/format";
import SimilarDecisions from "../components/SimilarDecisions";
import EmbeddingSync from "../components/EmbeddingSync";
import HistoryStats from "../components/HistoryStats";

const CATEGORIES = [
  "음식/식사",
  "진로/직업",
  "소비/쇼핑",
  "연애/관계",
  "일상/생활",
  "학습/자기계발",
  "여행/여가",
  "기타",
];

const STYLE_NAMES: Record<string, string> = {
  soft: "부드러운 공감형",
  objective: "객관적인 분석형",
  fact: "냉정한 팩트형",
};

const PAGE_SIZE = 10;

type Filters = {
  q: string;
  category: string;
  sort: "latest" | "oldest";
  bookmarked: boolean;
  page: number;
};

type HistoryPageResponse = {
  items: HistoryItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

// 고민 기록 화면 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export default function HistoryPage() {
  const { user, loading: authLoading } = useAuth();

  if (authLoading) return null;

  if (!user) {
    return (
      <div className="max-w-4xl mx-auto px-4 sm:px-6 py-10">
        <div className="flex flex-col items-center justify-center p-12 text-center border border-dashed border-slate-200 rounded-xl bg-slate-50/50">
          <div className="w-12 h-12 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center mb-4">
            <History className="w-6 h-6" />
          </div>

          <h3 className="text-base font-semibold text-slate-900 mb-1">
            로그인하면 고민 기록을 볼 수 있어요
          </h3>

          <p className="text-sm text-slate-500 max-w-sm mb-6 leading-relaxed">
            결정 도우미로 상담한 내용이 나만의 기록으로 저장됩니다.
          </p>

          <Link
            to="/login?next=/history"
            className="inline-flex items-center justify-center font-medium rounded-lg text-sm px-4 h-10 bg-blue-600 text-white hover:bg-blue-700 shadow-sm"
          >
            로그인하기
          </Link>
        </div>
      </div>
    );
  }

  return <HistoryList key={user.id} />;
}

// 고민 기록 목록 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
function HistoryList() {
  const { flash } = useFlash();

  const [filters, setFilters] = useState<Filters>({
    q: "",
    category: "전체",
    sort: "latest",
    bookmarked: false,
    page: 0,
  });

  const [query, setQuery] = useState("");
  const [mode, setMode] = useState<"keyword" | "semantic">("keyword");
  const [similarRequest, setSimilarRequest] = useState<{
    text: string;
    id: number;
  } | null>(null);
  const similarId = useRef(0);

  function changeMode(next: "keyword" | "semantic") {
    if (next === mode) return;
    setMode(next);
    setSimilarRequest(null);
    if (next === "keyword") {
      const value = query.slice(0, 100);
      setQuery(value);
      setFilters((current) => ({ ...current, q: value.trim(), page: 0 }));
    }
  }
  const [data, setData] = useState<HistoryPageResponse | null>(null);
  const [detail, setDetail] = useState<HistoryItem | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [bookmarkBusy, setBookmarkBusy] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [statsKey, setStatsKey] = useState(0);
  const [showStats, setShowStats] = useState(false);

  const requestId = useRef(0);
  const items = data?.items ?? null;

  const reload = useCallback(() => {
    setReloadKey((key) => key + 1);
  }, []);

  useEffect(() => {
    if (mode !== "keyword") return;
    const id = ++requestId.current;
    const controller = new AbortController();

    setLoading(true);
    setLoadError(null);
    setData(null);

    async function load() {
      try {
        const res = await api.get<HistoryPageResponse>("/history/page", {
          params: {
            ...filters,
            size: PAGE_SIZE,
          },
          signal: controller.signal,
        });

        if (id !== requestId.current || controller.signal.aborted) return;

        // 삭제나 북마크 해제로 현재 페이지가 사라지면
        // 마지막 유효 페이지로 이동합니다.
        const lastPage = Math.max(0, res.data.totalPages - 1);

        if (filters.page > lastPage) {
          setFilters((current) => ({
            ...current,
            page: lastPage,
          }));
          return;
        }

        setData(res.data);
      } catch (error) {
        if (id !== requestId.current || controller.signal.aborted) return;

        setLoadError(errorMessage(error, "기록을 불러오지 못했어요."));
      } finally {
        if (id === requestId.current && !controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    void load();

    return () => {
      controller.abort();
      requestId.current++;
    };
  }, [filters, reloadKey, mode]);

  // 검색어 입력 후 300ms 동안 추가 입력이 없으면 검색합니다.
  // 검색 조건이 바뀌면 첫 페이지부터 조회합니다.
  useEffect(() => {
    if (mode !== "keyword") return;
    const timer = window.setTimeout(() => {
      setFilters((current) =>
        current.q === query.trim()
          ? current
          : {
              ...current,
              q: query.trim(),
              page: 0,
            },
      );
    }, 300);

    return () => window.clearTimeout(timer);
  }, [query, mode]);

  const detailBusy = useRef(false);

  async function openSimilarDetail(id: number) {
    if (detailBusy.current) return;
    detailBusy.current = true;
    try {
      const res = await api.get<HistoryItem>(`/history/${id}`);
      setDetail(res.data);
    } catch (error) {
      flash(errorMessage(error, "기록을 불러오지 못했어요."));
    } finally {
      detailBusy.current = false;
    }
  }

  function refreshSimilar() {
    if (mode === "semantic" && similarRequest) {
      setSimilarRequest({ text: similarRequest.text, id: ++similarId.current });
    }
  }

  async function toggleBookmark(item: HistoryItem) {
    if (bookmarkBusy) return;

    setBookmarkBusy(true);

    try {
      await api.post(`/history/${item.id}/bookmark`);

      // 정렬과 전체 건수를 서버 기준으로 다시 반영합니다.
      reload();
    } catch (error) {
      flash(errorMessage(error));
    } finally {
      setBookmarkBusy(false);
    }
  }

  return (
    <div className="max-w-4xl mx-auto px-4 sm:px-6 py-10 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-200">
        <div>
          <div className="flex items-center gap-2 text-blue-700 text-xs font-semibold mb-1">
            <History className="w-4 h-4" />
            <span>나의 고민 회고 및 보관함</span>
          </div>

          <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-900 tracking-tight">
            나의 고민 기록
          </h1>

          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            지금까지의 고민과 선택을 돌아보세요.
          </p>
        </div>
      </div>

      <button
        type="button"
        aria-expanded={showStats}
        onClick={() => setShowStats((v) => !v)}
        className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
      >
        {showStats ? "고민 통계 접기" : "나의 고민 통계 보기"}
      </button>
      {showStats && <HistoryStats refreshKey={statsKey} />}

      <div className="rounded-lg bg-slate-50 border border-slate-200 p-3 flex items-start gap-2.5 text-xs text-slate-600">
        <Info className="w-4 h-4 text-blue-600 shrink-0 mt-0.5" />

        <p className="leading-relaxed">
          <strong>보안 안내:</strong> 분석 기록은 로그인한 본인만 볼 수 있도록
          서버에 보관됩니다. 기록을 눌러 실제로 어떤 선택을 했는지{" "}
          <strong>회고</strong>를 남겨 보세요.
        </p>
      </div>

      <div className="bg-white p-4 rounded-xl border border-slate-200 shadow-sm space-y-3">
        <form
          className="flex items-center gap-2"
          onSubmit={(e) => {
            e.preventDefault();
            if (mode === "keyword") {
              setFilters((current) => ({
                ...current,
                q: query.trim(),
                page: 0,
              }));
            } else if (query.trim()) {
              setSimilarRequest({
                text: query.trim(),
                id: ++similarId.current,
              });
            }
          }}
        >
          <div className="flex-1 relative">
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              aria-label="고민 검색어"
              placeholder={
                mode === "keyword"
                  ? "고민 제목이나 내용 검색..."
                  : "의미가 비슷한 고민을 찾아보세요..."
              }
              maxLength={mode === "keyword" ? 100 : 5000}
              className="w-full px-4 py-2 bg-white border border-slate-300 rounded-full text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 transition-shadow"
            />
          </div>

          <button
            type="submit"
            disabled={mode === "semantic" && !query.trim()}
            aria-label="검색"
            title="검색"
            className="rounded-lg bg-slate-100 p-2.5 text-slate-900 hover:bg-slate-200 disabled:opacity-50"
          >
            <Search className="w-5 h-5" />
          </button>
        </form>
        <div className="flex gap-2" role="group" aria-label="검색 방식">
          {(["keyword", "semantic"] as const).map((value) => (
            <button
              key={value}
              type="button"
              aria-pressed={mode === value}
              onClick={() => changeMode(value)}
              className={`rounded-full px-4 py-2 text-sm transition-colors ${mode === value ? "bg-slate-100 text-slate-900 font-medium" : "bg-transparent text-slate-500 hover:bg-slate-50"}`}
            >
              {value === "keyword" ? "일반 검색" : "AI 유사 검색"}
            </button>
          ))}
        </div>
        <p className="text-xs text-slate-500">
          {mode === "keyword"
            ? "입력한 키워드가 포함된 고민 기록을 검색합니다."
            : "의미가 비슷한 과거 고민을 최대 3개 찾습니다."}
        </p>
        {mode === "keyword" && (
          <div className="flex gap-2 flex-wrap">
            <select
              value={filters.category}
              onChange={(e) =>
                setFilters((current) => ({
                  ...current,
                  category: e.target.value,
                  page: 0,
                }))
              }
              className="bg-slate-50 border border-slate-200 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 cursor-pointer"
            >
              <option value="전체">전체 카테고리</option>

              {CATEGORIES.map((category) => (
                <option key={category} value={category}>
                  {category}
                </option>
              ))}
            </select>

            <select
              value={filters.sort}
              onChange={(e) =>
                setFilters((current) => ({
                  ...current,
                  sort: e.target.value as Filters["sort"],
                  page: 0,
                }))
              }
              className="bg-slate-50 border border-slate-200 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 cursor-pointer"
            >
              <option value="latest">즐겨찾기 우선 · 최신순</option>
              <option value="oldest">오래된순</option>
            </select>

            <button
              type="button"
              aria-pressed={filters.bookmarked}
              onClick={() =>
                setFilters((current) => ({
                  ...current,
                  bookmarked: !current.bookmarked,
                  page: 0,
                }))
              }
              className={`flex items-center gap-1.5 px-3 py-2 border rounded-lg text-sm transition-colors focus:outline-none ${
                filters.bookmarked
                  ? "bg-blue-50 text-blue-600 border-blue-200"
                  : "bg-slate-50 text-slate-600 border-slate-200 hover:bg-slate-100"
              }`}
            >
              <Star
                className={`w-4 h-4 ${filters.bookmarked ? "fill-blue-600" : ""}`}
              />
              <span className="whitespace-nowrap">즐겨찾기</span>
            </button>
          </div>
        )}
      </div>

      {mode === "semantic" && (
        <>
          <EmbeddingSync />

          {similarRequest ? (
            <SimilarDecisions
              key={similarRequest.id}
              text={similarRequest.text}
              onSelect={(id) => void openSimilarDetail(id)}
            />
          ) : (
            <p className="text-sm text-slate-500">
              검색어를 입력하고 검색 버튼을 눌러주세요.
            </p>
          )}
        </>
      )}
      {mode === "keyword" && (
        <>
          {loading && (
            <p role="status" className="text-sm text-slate-500">
              기록을 불러오는 중입니다...
            </p>
          )}

          {loadError && (
            <div
              role="alert"
              className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700"
            >
              <p>{loadError}</p>

              <button type="button" onClick={reload} className="mt-2 underline">
                다시 시도
              </button>
            </div>
          )}

          {!loading && !loadError && data && (
            <div
              className="flex items-center justify-between border-t border-slate-200 pt-4"
              aria-live="polite"
            >
              <h2 className="text-sm font-semibold text-slate-900">
                검색 결과
              </h2>
              <span className="text-sm text-slate-500">
                {data.totalElements}개
              </span>
            </div>
          )}

          {!loading && !loadError && items && items.length > 0 && (
            <div className="space-y-4">
              {items.map((item) => (
                <div
                  key={item.id}
                  role="button"
                  tabIndex={0}
                  onClick={() => setDetail(item)}
                  onKeyDown={(e) => {
                    if (
                      e.target === e.currentTarget &&
                      (e.key === "Enter" || e.key === " ")
                    ) {
                      e.preventDefault();
                      setDetail(item);
                    }
                  }}
                  className="p-5 bg-white border border-slate-200 rounded-xl shadow-sm hover:shadow-md transition-shadow cursor-pointer relative"
                >
                  <div className="flex justify-between items-start mb-2">
                    <span className="px-2 py-1 bg-blue-100 text-blue-700 text-[11px] font-bold rounded-md">
                      {item.category || "일반"}
                    </span>

                    <div className="flex items-center gap-3">
                      <span className="text-xs text-slate-400">
                        {formatDateTime(item.createdAt)}
                      </span>

                      <button
                        type="button"
                        title="즐겨찾기"
                        disabled={bookmarkBusy}
                        aria-label={
                          item.bookmarked ? "즐겨찾기 해제" : "즐겨찾기"
                        }
                        className="focus:outline-none transition-colors bg-transparent p-0"
                        onClick={(e) => {
                          e.stopPropagation();
                          void toggleBookmark(item);
                        }}
                      >
                        <Star
                          className={`w-5 h-5 ${
                            item.bookmarked
                              ? "text-yellow-400 fill-yellow-400"
                              : "text-slate-300 hover:text-yellow-400"
                          }`}
                        />
                      </button>
                    </div>
                  </div>

                  <h2 className="text-lg font-bold text-slate-900 mb-1 line-clamp-1">
                    {item.title}
                  </h2>

                  <p className="text-sm text-slate-500 line-clamp-2">
                    {item.dilemma}
                  </p>

                  {item.actualChoice && (
                    <p className="text-xs text-emerald-700 mt-2">
                      ✔ 실제 선택: {item.actualChoice}
                      {item.satisfactionScore
                        ? ` · 만족도 ${item.satisfactionScore}점`
                        : ""}
                    </p>
                  )}
                </div>
              ))}
            </div>
          )}

          {!loading && !loadError && items && items.length === 0 && (
            <div className="flex flex-col items-center justify-center p-12 text-center border border-dashed border-slate-200 rounded-xl bg-slate-50/50">
              <div className="w-12 h-12 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center mb-4">
                <Scale className="w-6 h-6" />
              </div>

              <h3 className="text-base font-semibold text-slate-900 mb-1">
                {filters.q || filters.category !== "전체" || filters.bookmarked
                  ? "조건에 맞는 기록이 없습니다"
                  : "아직 작성된 고민 기록이 없습니다"}
              </h3>

              <p className="text-sm text-slate-500 max-w-sm mb-6 leading-relaxed">
                어떤 결정을 내려야 할지 고민되는 순간이 있다면, 선택지 비교를
                시작해 보세요!
              </p>

              <Link
                to="/decision"
                className="inline-flex items-center justify-center font-medium rounded-lg transition-all duration-150 whitespace-nowrap text-sm px-4 py-2 gap-2 h-10 bg-blue-600 text-white hover:bg-blue-700 active:bg-blue-800 shadow-sm"
              >
                새로운 고민 시작하기
              </Link>
            </div>
          )}

          {!loading && !loadError && data && data.totalPages > 0 && (
            <nav
              aria-label="고민 기록 페이지"
              className="flex items-center justify-center gap-4"
            >
              <button
                type="button"
                disabled={data.page === 0}
                onClick={() =>
                  setFilters((current) => ({
                    ...current,
                    page: Math.max(0, current.page - 1),
                  }))
                }
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm disabled:opacity-40"
              >
                이전
              </button>

              <span aria-live="polite" className="text-sm text-slate-600">
                {data.page + 1} / {data.totalPages} 페이지
              </span>

              <button
                type="button"
                disabled={data.page + 1 >= data.totalPages}
                onClick={() =>
                  setFilters((current) => ({
                    ...current,
                    page: current.page + 1,
                  }))
                }
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm disabled:opacity-40"
              >
                다음
              </button>
            </nav>
          )}
        </>
      )}

      {detail && (
        <DetailModal
          item={detail}
          onClose={() => setDetail(null)}
          onSaved={(updated) => {
            setData((current) =>
              current
                ? {
                    ...current,
                    items: current.items.map((item) =>
                      item.id === updated.id ? updated : item,
                    ),
                  }
                : current,
            );

            setDetail(null);
            refreshSimilar();
            setStatsKey((key) => key + 1);
            flash("회고가 저장되었습니다!");
          }}
          onDeleted={() => {
            reload();
            setDetail(null);
            refreshSimilar();
            setStatsKey((key) => key + 1);
            flash("기록을 삭제했습니다.");
          }}
        />
      )}

      <footer className="border-t border-slate-200 mt-10 pt-6 text-xs text-slate-500">
        <div className="flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <span className="text-blue-600 font-bold">🛡️</span>

            <span>
              안내: PickMe AI의 분석 및 추천은 합리적 판단을 돕기 위한{" "}
              <strong>참고용</strong>이며, 모든 최종 결정권과 책임은 사용자
              본인에게 있습니다.
            </span>
          </div>

          <div className="shrink-0 text-slate-400">
            &copy; 2026 PickMe AI. All rights reserved.
          </div>
        </div>
      </footer>
    </div>
  );
}

// 상세 Modal 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
function DetailModal(props: {
  item: HistoryItem;
  onClose: () => void;
  onSaved: (item: HistoryItem) => void;
  onDeleted: (id: number) => void;
}) {
  const { item, onClose } = props;
  const { flash } = useFlash();

  const [actualChoice, setActualChoice] = useState(item.actualChoice ?? "");

  const [score, setScore] = useState(
    item.satisfactionScore ? String(item.satisfactionScore) : "",
  );

  const [note, setNote] = useState(item.retrospectiveNote ?? "");

  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };

    document.addEventListener("keydown", onKey);

    return () => {
      document.removeEventListener("keydown", onKey);
    };
  }, [onClose]);

  async function save() {
    setBusy(true);

    try {
      const res = await api.put<HistoryItem>(
        `/history/${item.id}/retrospective`,
        {
          actualChoice: actualChoice.trim(),
          satisfactionScore: score,
          retrospectiveNote: note.trim(),
        },
      );

      props.onSaved(res.data);
    } catch (error) {
      flash(errorMessage(error, "저장에 실패했습니다."));
      setBusy(false);
    }
  }

  async function remove() {
    if (!window.confirm("이 기록을 정말 삭제하시겠습니까?")) {
      return;
    }

    setBusy(true);

    try {
      await api.delete(`/history/${item.id}`);
      props.onDeleted(item.id);
    } catch (error) {
      flash(errorMessage(error, "삭제에 실패했습니다."));
      setBusy(false);
    }
  }

  const hasResult = Boolean(item.result) || item.options.length > 0;

  return (
    <div
      className="fixed inset-0 bg-black/50 z-50 flex items-center justify-center p-4"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="modalTitle"
        className="bg-white rounded-2xl shadow-xl max-w-2xl w-full max-h-[90vh] overflow-y-auto"
      >
        <div className="sticky top-0 bg-white border-b border-slate-200 px-6 py-4 flex justify-between items-center rounded-t-2xl z-10">
          <h2 id="modalTitle" className="text-xl font-bold text-slate-900">
            {item.title || "제목 없음"}
          </h2>

          <button
            type="button"
            onClick={onClose}
            aria-label="닫기"
            className="text-slate-400 hover:text-slate-600 transition-colors bg-transparent p-0"
          >
            <X className="w-6 h-6" />
          </button>
        </div>

        <div className="p-6 space-y-5">
          <div className="flex items-center gap-3 text-sm flex-wrap">
            <span className="px-2.5 py-1 bg-blue-100 text-blue-700 text-xs font-bold rounded-md">
              {item.category || "일반"}
            </span>

            <span className="text-slate-400">
              {formatDateTime(item.createdAt)}
            </span>

            {item.style && (
              <span className="text-slate-400">
                · {STYLE_NAMES[item.style] ?? item.style}
              </span>
            )}
          </div>

          <div>
            <h3 className="text-sm font-semibold text-slate-500 mb-1">
              고민 내용
            </h3>

            <p className="text-slate-800 leading-relaxed whitespace-pre-wrap">
              {item.dilemma}
            </p>
          </div>

          {(item.criteria && item.criteria !== "지정 없음") ||
          item.conditions ? (
            <div className="text-sm text-slate-600 space-y-1">
              {item.criteria && item.criteria !== "지정 없음" && (
                <p>
                  <strong>판단 기준:</strong> {item.criteria}
                </p>
              )}

              {item.conditions && (
                <p>
                  <strong>추가 조건:</strong> {item.conditions}
                </p>
              )}
            </div>
          ) : null}

          {hasResult && (
            <div>
              <h3 className="text-sm font-semibold text-slate-500 mb-2">
                AI 분석 결과
              </h3>

              <div className="bg-slate-50 rounded-xl p-4 text-sm text-slate-700 space-y-2">
                {item.options.length > 0 && (
                  <>
                    <p>
                      <strong>선택지:</strong>
                    </p>

                    <ul className="list-disc list-inside space-y-1">
                      {item.options.map((option, index) => (
                        <li key={index}>
                          {option.title}
                          {option.note ? ` - ${option.note}` : ""}
                        </li>
                      ))}
                    </ul>
                  </>
                )}

                {item.result && (
                  <p className="whitespace-pre-line mt-2">{item.result}</p>
                )}
              </div>
            </div>
          )}

          <div className="border-t border-slate-200 pt-5">
            <h3 className="text-sm font-semibold text-slate-500 mb-3">
              나의 회고
            </h3>

            <div className="space-y-4">
              <div>
                <label
                  htmlFor="actualChoice"
                  className="block text-xs font-medium text-slate-600 mb-1"
                >
                  실제로 선택한 것
                </label>

                <input
                  type="text"
                  id="actualChoice"
                  maxLength={500}
                  value={actualChoice}
                  onChange={(e) => setActualChoice(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                  placeholder="실제로 어떤 선택을 했나요?"
                />
              </div>

              <div>
                <label
                  htmlFor="satisfaction"
                  className="block text-xs font-medium text-slate-600 mb-1"
                >
                  만족도 (1~5점)
                </label>

                <select
                  id="satisfaction"
                  value={score}
                  onChange={(e) => setScore(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                >
                  <option value="">선택 안 함</option>
                  <option value="1">1점 - 매우 불만족</option>
                  <option value="2">2점 - 불만족</option>
                  <option value="3">3점 - 보통</option>
                  <option value="4">4점 - 만족</option>
                  <option value="5">5점 - 매우 만족</option>
                </select>
              </div>

              <div>
                <label
                  htmlFor="retrospectiveNote"
                  className="block text-xs font-medium text-slate-600 mb-1"
                >
                  회고 노트
                </label>

                <textarea
                  id="retrospectiveNote"
                  rows={3}
                  maxLength={2000}
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                  placeholder="이 결정에 대해 느낀 점이나 배운 점을 적어보세요."
                />
              </div>
            </div>
          </div>
        </div>

        <div className="sticky bottom-0 bg-white border-t border-slate-200 px-6 py-4 flex justify-between gap-3 rounded-b-2xl">
          <button
            type="button"
            disabled={busy}
            onClick={() => void remove()}
            className="px-4 py-2 text-sm text-red-600 bg-transparent hover:bg-red-50 rounded-lg transition-colors"
          >
            삭제
          </button>

          <div className="flex gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-sm text-slate-600 bg-transparent hover:bg-slate-100 rounded-lg transition-colors"
            >
              닫기
            </button>

            <button
              type="button"
              disabled={busy}
              onClick={() => void save()}
              className="px-5 py-2 text-sm bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors"
            >
              회고 저장
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
