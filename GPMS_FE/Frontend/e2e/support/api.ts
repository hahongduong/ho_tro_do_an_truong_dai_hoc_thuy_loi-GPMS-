import type { APIRequestContext, Cookie } from '@playwright/test';

export interface LoginPostmanResult {
  token: string;
  authenticated: boolean;
  name: string;
  roles: string[];
}

export function getApiBaseUrl(): string {
  const apiUrl = process.env.E2E_API_URL?.trim();
  if (!apiUrl) {
    throw new Error('Chưa cấu hình E2E_API_URL trong .env.e2e');
  }
  return apiUrl.replace(/\/+$/, '');
}

/**
 * Gọi POST /login-postman để lấy JWT hợp lệ cho tài khoản test (bỏ qua Google OAuth).
 */
export async function loginPostman(
  request: APIRequestContext,
  email: string,
): Promise<LoginPostmanResult> {
  const apiUrl = getApiBaseUrl();
  const res = await request.post(`${apiUrl}/login-postman`, {
    headers: { 'Content-Type': 'text/plain' },
    data: email,
  });
  if (!res.ok()) {
    throw new Error(`POST /login-postman thất bại với HTTP ${res.status()}`);
  }
  const json = await res.json();
  if (json.code !== 1000 || !json.data?.token) {
    throw new Error(`POST /login-postman trả code = ${json.code}`);
  }
  return {
    token: json.data.token,
    authenticated: Boolean(json.data.authenticated),
    name: json.data.name ?? '',
    roles: Array.isArray(json.data.role) ? json.data.role : [],
  };
}

/** Đăng nhập qua /login-postman, chỉ lấy token. */
export async function loginByEmail(request: APIRequestContext, email: string): Promise<string> {
  return (await loginPostman(request, email.trim())).token;
}

/** Gọi API backend bằng cookie access_token, trả về HTTP status và body. */
export async function apiCall<T = any>(
  request: APIRequestContext,
  token: string,
  method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE',
  endpoint: string,
  options?: {
    params?: Record<string, string | number | boolean | undefined>;
    data?: unknown;
  },
): Promise<{ status: number; body: T }> {
  const url = `${getApiBaseUrl()}${endpoint.startsWith('/') ? endpoint : `/${endpoint}`}`;
  const headers: Record<string, string> = {
    Cookie: `access_token=${token}`,
  };
  if (options?.data !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  const res = await request.fetch(url, {
    method,
    headers,
    params: options?.params as Record<string, string | number | boolean> | undefined,
    data: options?.data,
  });

  let body: any = null;
  try {
    body = await res.json();
  } catch {
    body = await res.text();
  }
  return { status: res.status(), body };
}

/**
 * Tạo cookie access_token cho domain backend để gắn vào BrowserContext.
 */
export function buildAccessTokenCookie(token: string, apiUrl = getApiBaseUrl()): Parameters<import('@playwright/test').BrowserContext['addCookies']>[0][number] {
  const hostname = new URL(apiUrl).hostname;
  return {
    name: 'access_token',
    value: token,
    domain: hostname,
    path: '/',
    httpOnly: true,
    sameSite: 'Lax',
  };
}

/**
 * Đọc claim `jti` từ payload của JWT (không xác minh chữ ký).
 */
export function extractJwtId(token: string): string {
  const parts = token.split('.');
  if (parts.length < 2) {
    throw new Error('Token không đúng định dạng JWT');
  }
  const payloadJson = Buffer.from(parts[1], 'base64url').toString('utf8');
  const payload = JSON.parse(payloadJson) as { jti?: string };
  if (!payload.jti) {
    throw new Error('JWT không chứa claim jti');
  }
  return payload.jti;
}
