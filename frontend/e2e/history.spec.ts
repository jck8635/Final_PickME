// 고민 기록 — Playwright 테스트 시나리오로 브라우저 또는 HTTP API 동작을 검증한다.
// expect는 실제 값 또는 UI 상태가 기대 조건을 만족하는지 검증한다.
import {test,expect} from '@playwright/test';import {login,response} from './support';
test('고민기록 조회 및 통계 API',async({page})=>{await login(page);const list=response(page,'/history/page');await page.goto('/history');const r=await list;expect(r.ok()).toBeTruthy();expect((await r.request().allHeaders()).authorization?.startsWith('Bearer ')).toBe(true);await expect(page.getByRole('heading',{name:'나의 고민 기록'})).toBeVisible();const stats=response(page,'/history/stats');await page.getByRole('button',{name:'나의 고민 통계 보기'}).click();expect((await stats).ok()).toBeTruthy();});
