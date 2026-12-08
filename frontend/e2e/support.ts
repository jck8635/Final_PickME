// 지원 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
// expect는 실제 값 또는 UI 상태가 기대 조건을 만족하는지 검증한다.
// 비동기 함수는 외부 요청 등의 완료를 기다리는 흐름을 표현한다.
import { expect, type Page } from "@playwright/test";
// guard 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function guard() {
  if (process.env.E2E_TEST_DB_CONFIRMED !== "yes")
    throw new Error("테스트 DB 연결 확인 후 E2E_TEST_DB_CONFIRMED=yes 설정");
}
// env 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function env(key: string) {
  const v = process.env[key];
  if (!v) throw new Error(`${key} 설정 필요`);
  return v;
}
// 응답 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function response(page: Page, path: string, method = "GET") {
  return page.waitForResponse(
    (r) =>
      new URL(r.url()).pathname === `/api${path}` &&
      r.request().method() === method,
    { timeout: 320000 },
  );
}
// 로그인 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export async function login(page: Page) {
  guard();
  await page.goto("/login");
  await page.locator("#email").fill(env("E2E_EMAIL"));
  await page.locator("#password").fill(env("E2E_PASSWORD"));
  const pending = response(page, "/auth/login", "POST");
  await page.getByRole("button", { name: "로그인", exact: true }).click();
  const r = await pending;
  if (!r.ok()) {
    console.error("로그인 실패 HTTP 상태:", r.status());
    console.error("로그인 실패 응답:", await r.text());
  }
  expect(r.ok()).toBeTruthy();
  await expect(
    page.getByRole("link", { name: "마이페이지", exact: true }),
  ).toBeVisible();
  return r;
}
