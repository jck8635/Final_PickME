import { test as base, expect, type Page } from "@playwright/test";
import { login } from "./support";

// 이 파일에서만 인증된 페이지를 재사용한다. Refresh Token 복제는 하지 않는다.
const test = base.extend<{}, { authenticatedPage: Page }>({
  authenticatedPage: [
    async ({ browser }, use, workerInfo) => {
      const context = await browser.newContext({
        baseURL: workerInfo.project.use.baseURL,
        viewport: workerInfo.project.use.viewport ?? {
          width: 1280,
          height: 720,
        },
      });
      try {
        const page = await context.newPage();
        await login(page);
        await use(page);
      } finally {
        await context.close();
      }
    },
    { scope: "worker", timeout: 60000 },
  ],
  page: async ({ authenticatedPage }, use) => {
    await use(authenticatedPage);
  },
});

test.describe.configure({ mode: "serial" });

// 상담 응답만 고정하여 예측 UI 검증을 외부 LLM 응답과 분리한다.
const analysis = "테스트 상담 결과: 예산과 성능을 비교합니다.";
const endpoint = "**/api/decisions/predict-satisfaction";
const panel = (page: Page) => page.locator(".sp-panel");
const numbers = (page: Page) => panel(page).locator("input[type=number]");
const sliders = (page: Page) => panel(page).locator("input[type=range]");
const run = (page: Page) =>
  panel(page).getByRole("button", { name: "선택지별 만족도 예측" });
const defaults = (page: Page) =>
  panel(page).getByRole("button", { name: "미입력 항목 50으로 채우기" });
async function mockPrediction(page: Page) {
  await page.route(endpoint, async (route) => {
    const data = route.request().postDataJSON();
    await route.fulfill({
      json: {
        score: data.budget_fit > 0.7 ? 4.38 : 3.11,
        model: "MLP",
        synthetic_only: true,
      },
    });
  });
}
async function fill(page: Page) {
  await defaults(page).click();
  await numbers(page).first().fill("90");
}

test.setTimeout(60000);
test.beforeEach(async ({ page }) => {
  await test.step("로그인 및 결정 도우미 이동", async () => {
    await page.unrouteAll({ behavior: "wait" });
    await page.setViewportSize({ width: 1280, height: 720 });
    // SPA 내부 이동으로 Access Token을 유지하고 이전 컴포넌트를 언마운트한다.
    await page.locator('a.brand[href="/"]').click();
    await expect(page).toHaveURL(/\/$/);
    await page.evaluate(() => {
      for (const key of Object.keys(localStorage)) {
        if (key.startsWith("decision_temp_data_")) localStorage.removeItem(key);
      }
    });
    await page.locator('a[href="/decision"]').first().click({ timeout: 10000 });
    await expect(page).toHaveURL(/\/decision(?:[?#].*)?$/);
    await expect(
      page.getByRole("link", { name: "마이페이지", exact: true }),
    ).toBeVisible();
    await expect(page.locator("#content")).toBeVisible();
  });
  await test.step("상담 입력 및 모의 응답 확인", async () => {
    await expect(panel(page)).toHaveCount(0);
    await expect(page.locator("#title")).toHaveValue("");
    await page.route("**/api/decisions/consult", (route) =>
      route.fulfill({
        status: 200,
        json: { result: analysis, questions: [], decisionId: null },
      }),
    );
    await page.locator("#title").fill("만족도 예측 테스트");
    await page.locator("#content").fill("개발용 노트북 두 가지를 비교합니다.");
    await page.locator("#option-title-0").fill("중급형");
    await page.locator("#option-title-1").fill("고성능");
    await expect(page.locator("#content")).toHaveValue(
      "개발용 노트북 두 가지를 비교합니다.",
    );
    const [res] = await Promise.all([
      page.waitForResponse(
        (r) =>
          new URL(r.url()).pathname === "/api/decisions/consult" &&
          r.request().method() === "POST",
        { timeout: 10000 },
      ),
      page
        .locator('button[form="decision-form"][type="submit"]')
        .click({ timeout: 10000 }),
    ]);
    expect(res.status()).toBe(200);
    await expect(page.getByText(analysis, { exact: true })).toBeVisible({
      timeout: 10000,
    });
    await expect(panel(page)).toBeVisible({ timeout: 10000 });
  });
});

test("SAT-01 예측 영역 및 초기 실행 제한", async ({ page }) => {
  await expect(
    panel(page).getByRole("heading", { name: "선택 만족도 비교" }),
  ).toBeVisible();
  await expect(numbers(page)).toHaveCount(8);
  await expect(run(page)).toBeDisabled();
});
test("SAT-02 슬라이더와 숫자 양방향 연동", async ({ page }) => {
  await numbers(page).first().fill("75");
  await expect(sliders(page).first()).toHaveValue("75");
  await sliders(page).first().focus();
  await sliders(page).first().press("ArrowRight");
  await expect(numbers(page).first()).toHaveValue("76");
});
test("SAT-03 미입력 항목만 중립값 적용", async ({ page }) => {
  await fill(page);
  await defaults(page).click();
  await expect(numbers(page).first()).toHaveValue("90");
  for (let i = 1; i < 8; i++)
    await expect(numbers(page).nth(i)).toHaveValue("50");
  await expect(run(page)).toBeEnabled();
});
test("SAT-04 접기 펼치기 입력 유지", async ({ page }) => {
  await fill(page);
  await panel(page).getByRole("button", { name: "평가 입력 접기" }).click();
  await expect(numbers(page)).toHaveCount(0);
  await panel(page).getByRole("button", { name: "평가 입력 펼치기" }).click();
  await expect(numbers(page).first()).toHaveValue("90");
});
test("SAT-05 실제 예측 API 및 화면 응답 일치", async ({ page }) => {
  await fill(page);
  const responses: import("@playwright/test").Response[] = [];
  const collect = (r: import("@playwright/test").Response) => {
    if (
      new URL(r.url()).pathname === "/api/decisions/predict-satisfaction" &&
      r.request().method() === "POST"
    )
      responses.push(r);
  };
  page.on("response", collect);
  try {
    await run(page).click();
    await expect(panel(page).getByRole("meter")).toHaveCount(2);
  } finally {
    page.off("response", collect);
  }
  expect(responses).toHaveLength(2);
  const scores = [];
  for (const r of responses) {
    expect(r.status()).toBe(200);
    const data = await r.json();
    expect(data.model).toBe("MLP");
    expect(data.synthetic_only).toBe(true);
    expect(data.score).toBeGreaterThanOrEqual(1);
    expect(data.score).toBeLessThanOrEqual(5);
    scores.push(data.score);
  }
  const shown = await panel(page)
    .getByRole("meter")
    .evaluateAll((nodes) =>
      nodes.map((n) => Number(n.getAttribute("aria-valuenow"))),
    );
  expect(shown.sort((a, b) => a - b)).toEqual(scores.sort((a, b) => a - b));
});
test("SAT-06 최고 점수 강조 (모의 응답)", async ({ page }) => {
  await mockPrediction(page);
  await fill(page);
  await run(page).click();
  await expect(panel(page).locator(".sp-best")).toHaveCount(1);
  await expect(panel(page).locator(".sp-best")).toContainText("중급형");
});
test("SAT-07 입력 변경 시 이전 결과 제거", async ({ page }) => {
  await mockPrediction(page);
  await fill(page);
  await run(page).click();
  await expect(panel(page).getByRole("meter")).toHaveCount(2);
  await panel(page).getByRole("button", { name: "평가 입력 펼치기" }).click();
  await numbers(page).first().fill("60");
  await expect(panel(page).getByRole("meter")).toHaveCount(0);
});
test("SAT-08 모바일 카드 세로 배치", async ({ page }) => {
  await page.setViewportSize({
    width: 390,
    height: 844,
  });

  const cards = panel(page).locator(".sp-option");

  await expect(cards).toHaveCount(2);

  await expect
    .poll(
      async () => {
        const a = await cards.nth(0).boundingBox();
        const b = await cards.nth(1).boundingBox();

        if (!a || !b) return false;

        return (
          b.y >= a.y + a.height - 1 &&
          Math.abs(a.x - b.x) <= 1 &&
          a.x >= 0 &&
          b.x >= 0 &&
          a.x + a.width <= 391 &&
          b.x + b.width <= 391
        );
      },
      {
        timeout: 5000,
        message: "모바일 카드 세로 배치 및 화면 이탈 검증",
      },
    )
    .toBe(true);
});
test("SAT-09 입력 범위 제한", async ({ page }) => {
  await numbers(page).first().fill("120");
  await expect(numbers(page).first()).toHaveValue("100");
  await numbers(page).first().fill("-10");
  await expect(numbers(page).first()).toHaveValue("0");
});
test("SAT-10 예측 API 오류 시 기존 상담 유지", async ({ page }) => {
  await page.route(endpoint, (route) =>
    route.fulfill({ status: 503, json: { message: "test failure" } }),
  );
  await fill(page);
  await run(page).click();
  await expect(panel(page).getByRole("alert")).toContainText(
    "예측 기능을 사용할 수 없습니다",
  );
  await expect(page.getByText(analysis, { exact: true })).toBeVisible();
  await expect(panel(page).getByRole("meter")).toHaveCount(0);
});
