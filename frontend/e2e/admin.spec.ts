// 관리자 — Playwright 테스트 시나리오로 브라우저 또는 HTTP API 동작을 검증한다.
// expect는 실제 값 또는 UI 상태가 기대 조건을 만족하는지 검증한다.
import {test,expect} from '@playwright/test';import {login,response,guard,env} from './support';
test('일반 회원 관리자 화면 접근 차단',async({page})=>{await login(page);await page.goto('/admin');await expect(page).toHaveURL(/\/admin\/login/);});
test('관리자 로그인 및 운영 API 조회',async({page})=>{guard();await page.goto('/admin/login');await page.locator('#admin-username').fill(env('E2E_ADMIN_USERNAME'));await page.locator('#admin-password').fill(env('E2E_ADMIN_PASSWORD'));const logged=response(page,'/admin/auth/login','POST');const overview=response(page,'/admin/overview');await page.getByRole('button',{name:'관리자 로그인',exact:true}).click();expect((await logged).ok()).toBeTruthy();expect((await overview).ok()).toBeTruthy();await expect(page).toHaveURL(/\/admin$/);});
