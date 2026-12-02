// 반응형 — Playwright 테스트 시나리오로 브라우저 또는 HTTP API 동작을 검증한다.
// expect는 실제 값 또는 UI 상태가 기대 조건을 만족하는지 검증한다.
// 뷰포트 크기를 변경해 기기별 화면 배치를 재현한다.
// 비동기 함수는 외부 요청 등의 완료를 기다리는 흐름을 표현한다.
import { test, expect, type Page } from '@playwright/test';

// Read-only UI checks. Existing globalSetup requires a confirmed dev database.
// no Overflow 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
async function noOverflow(page: Page) {
  await expect.poll(() => page.evaluate(() =>
    document.documentElement.scrollWidth - document.documentElement.clientWidth
  ), { message: '페이지 전체 가로 넘침 (px)' }).toBeLessThanOrEqual(1);
}
// open 회원가입 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
async function openSignup(page: Page) {
  await page.goto('/signup');
  await expect(page.locator('#signup-title')).toBeVisible();
}
const sizes = [
  { id: '01', name: 'PC', width: 1920, height: 1080 },
  { id: '02', name: '태블릿', width: 768, height: 1024 },
  { id: '03', name: '모바일', width: 390, height: 844 },
  { id: '04', name: '소형 모바일', width: 320, height: 568 },
];
for (const { id, name, width, height } of sizes) {
  test(`RWD-${id} ${name} 메인 및 회원가입 레이아웃`, async ({ page }) => {
    await page.setViewportSize({ width, height });
    await page.goto('/');
    await expect(page.locator('#home-title')).toBeVisible();
    await expect(page.locator('.pm-feature')).toHaveCount(4);
    await noOverflow(page);
    await openSignup(page);
    await expect(page.locator('#email')).toBeVisible();
    await expect(page.locator('#password')).toBeVisible();
    await noOverflow(page);
  });
}
test.describe('반응형 UI 상호작용', () => {
  test.use({ viewport: { width: 390, height: 844 } });
  test('RWD-05 화면 크기 변경 및 카드 재배치', async ({ page }) => {
    await page.goto('/');
    const cards = page.locator('.pm-feature');
    await expect(cards).toHaveCount(4);
    await page.setViewportSize({ width: 1920, height: 1080 });
    const desktop = await cards.first().boundingBox();
    const desktopSecond = await cards.nth(1).boundingBox();
    expect(desktop).not.toBeNull();
    expect(desktopSecond).not.toBeNull();
    expect(Math.abs(desktop!.y - desktopSecond!.y)).toBeLessThan(2);
    for (const width of [901, 900, 899, 641, 640, 639, 381, 380, 379, 320]) {
      await page.setViewportSize({ width, height: 844 });
      await noOverflow(page);
    }
    const first = await cards.first().boundingBox();
    const second = await cards.nth(1).boundingBox();
    expect(first).not.toBeNull();
    expect(second).not.toBeNull();
    expect(second!.y).toBeGreaterThanOrEqual(first!.y + first!.height - 1);
  });
  test('RWD-06 추가정보 기본 접힘', async ({ page }) => {
    await openSignup(page);
    await expect(page.locator('.pm-signup-extra')).toHaveJSProperty('open', false);
    await expect(page.locator('#signup-birth-year')).toBeHidden();
    await expect(page.locator('button[type=submit]')).toBeVisible();
  });
  test('RWD-07 추가정보 접기 및 펼치기', async ({ page }) => {
    await openSignup(page);
    const summary = page.locator('.pm-signup-extra-summary');
    await summary.click();
    await expect(page.locator('#signup-birth-year')).toBeVisible();
    await expect(page.locator('#signup-bio')).toBeVisible();
    await noOverflow(page);
    await summary.click();
    await expect(page.locator('#signup-bio')).toBeHidden();
  });
  test('RWD-08 추가정보 입력값 유지', async ({ page }) => {
    await openSignup(page);
    const summary = page.locator('.pm-signup-extra-summary');
    await summary.click();
    const field = page.locator('#signup-occupation');
    await field.fill('테스트 직업');
    await summary.click();
    await expect(field).toBeHidden();
    await summary.click();
    await expect(field).toHaveValue('테스트 직업');
  });
  test('RWD-09 모바일 메뉴 이동', async ({ page }) => {
    await page.goto('/');
    const nav = page.locator('header nav');
    await nav.getByRole('link', { name: 'AI 상담', exact: true }).click();
    await expect(page).toHaveURL(/\/chat$/);
    await nav.getByRole('link', { name: '결정 도우미', exact: true }).click();
    await expect(page).toHaveURL(/\/decision$/);
    await nav.getByRole('link', { name: '커뮤니티', exact: true }).click();
    await expect(page).toHaveURL(/\/community$/);
    await noOverflow(page);
  });
  test('RWD-10 모바일 AI 상담 입력 (전송 없음)', async ({ page }) => {
    await page.goto('/chat');
    const input = page.locator('#user-input');
    await expect(input).toBeVisible();
    await input.fill('모바일 화면 테스트');
    await expect(input).toHaveValue('모바일 화면 테스트');
    await expect(page.locator('#send-btn')).toBeEnabled();
    await noOverflow(page);
  });
  test('RWD-11 모바일 결정 도우미 입력', async ({ page }) => {
    await page.goto('/decision');
    await expect(page.locator('#decision-form')).toBeVisible();
    await page.locator('#title').fill('모바일 결정 테스트');
    await page.locator('#content').fill('두 가지 선택지를 비교합니다.');
    await expect(page.locator('#title')).toHaveValue('모바일 결정 테스트');
    await expect(page.locator('#options-form')).toBeVisible();
    await noOverflow(page);
  });
  test('RWD-12 모바일 커뮤니티 검색 UI', async ({ page }) => {
    await page.goto('/community');
    await expect(page.getByRole('heading', { name: '함께 고르는 커뮤니티' })).toBeVisible();
    const search = page.getByPlaceholder('제목, 내용, 선택지 검색');
    await search.fill('모바일 테스트');
    await expect(search).toHaveValue('모바일 테스트');
    await expect(page.getByRole('button', { name: '검색', exact: true })).toBeVisible();
    await noOverflow(page);
  });
});
