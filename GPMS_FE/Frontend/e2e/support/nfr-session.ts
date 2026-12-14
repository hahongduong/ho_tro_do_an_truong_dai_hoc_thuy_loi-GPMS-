import type { APIRequestContext, BrowserContext, Page } from '@playwright/test';
import { buildAccessTokenCookie, getApiBaseUrl, loginPostman } from './api';

/**
 * Tiện ích phiên đăng nhập cho spec 5.4 (Security + Performance).
 * Email đọc từ biến môi trường, token chỉ giữ trong bộ nhớ, không in ra log.
 */

export const LECTURER_URL = 'http://localhost:5173';
export const STUDENT_URL = 'http://localhost:5174';

/** Đọc email tài khoản test; thiếu biến thì trả null để spec tự quyết định skip hay báo lỗi. */
export function readRoleEmail(envVar: string): string | null {
  const email = process.env[envVar]?.trim();
  return email ? email : null;
}

export function requireRoleEmail(envVar: string): string {
  const email = readRoleEmail(envVar);
  if (!email) {
    throw new Error(`Chưa cấu hình biến môi trường ${envVar} trong .env.e2e`);
  }
  return email;
}

/** Đăng nhập bằng /login-postman và trả token mới (mỗi lần gọi là một JWT riêng). */
export async function freshToken(request: APIRequestContext, envVar: string): Promise<string> {
  const result = await loginPostman(request, requireRoleEmail(envVar));
  return result.token;
}

/** Gắn cookie access_token của role vào context để mở giao diện như user đã đăng nhập. */
export async function signInContext(
  context: BrowserContext,
  request: APIRequestContext,
  envVar: string,
): Promise<string> {
  const token = await freshToken(request, envVar);
  await context.addCookies([buildAccessTokenCookie(token)]);
  return token;
}

export function bearer(token: string): Record<string, string> {
  return { Authorization: `Bearer ${token}` };
}

export function apiUrl(pathname: string): string {
  return `${getApiBaseUrl()}${pathname}`;
}

/** Kiểm tra URL response có thuộc API backend và đúng đường dẫn hay không. */
export function isApiCall(url: string, pathname: string): boolean {
  try {
    const u = new URL(url);
    return u.origin === new URL(getApiBaseUrl()).origin && u.pathname === pathname;
  } catch {
    return false;
  }
}

/** Chờ trình duyệt vẽ xong khung hình kế tiếp (dùng làm mốc "đã hiển thị" sau khi nhận API). */
export async function nextFrame(page: Page): Promise<void> {
  await page.evaluate(() => new Promise<void>((resolve) => requestAnimationFrame(() => resolve())));
}

/** Theo dõi dấu hiệu XSS chạy được: dialog bật lên, hoặc biến window.__xss bị gán. */
export function watchDialogs(page: Page): { fired: string[] } {
  const state = { fired: [] as string[] };
  page.on('dialog', async (dialog) => {
    state.fired.push(`${dialog.type()}: ${dialog.message()}`);
    await dialog.dismiss().catch(() => undefined);
  });
  return state;
}
