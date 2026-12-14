import { test, expect, type Response } from '@playwright/test';
import { defineSecCase } from '../../../support/nfr-case';
import { getApiBaseUrl } from '../../../support/api';
import {
  apiUrl, bearer, freshToken, isApiCall, LECTURER_URL, signInContext,
} from '../../../support/nfr-session';

// 5.4 Security — SQL injection, CORS, lộ thông tin lỗi, security header, WebSocket STOMP.
// Chỉ chạy trên localhost; payload SQL là chuỗi tìm kiếm vô hại, không ghi dữ liệu.

const LEAK_PATTERN = /Exception|\bat (com|org|java)\.|\.java:\d+|stack ?trace|Hibernate|JDBC|SQLState|syntax error|org\.springframework|SELECT\s.+\sFROM/i;

// ---------------------------------------------------------------------------
// TC-SEC-167 SQL injection qua ô tìm kiếm sinh viên (TBM)
// ---------------------------------------------------------------------------
const SEC_167 = defineSecCase({
  id: 'TC-SEC-167',
  scenario: 'SQL injection in the student search box does not break the query or leak extra rows',
  roleSession: 'Head of major (logged in)',
  given: 'Head of major opens "Quản lý sinh viên" (/department/student-management); the normal list returns N students',
  when: `Type "' OR '1'='1" and then "1' UNION SELECT email FROM account -- " into "Tìm kiếm sinh viên" (GET /student?keyword=...)`,
  then: 'Each search returns HTTP 200, code 1000; totalElements ≤ N (payload treated as plain text); no HTTP 500 and no SQL/stack trace in the response',
  priority: 'Medium',
});

async function totalOf(res: Response): Promise<number> {
  const body = await res.json();
  expect(body.code).toBe(1000);
  return Number(body.data?.totalElements ?? body.data?.content?.length ?? 0);
}

test(SEC_167.title, { annotation: SEC_167.annotation }, async ({ context, page, request }) => {
  await signInContext(context, request, 'E2E_EMAIL_HEAD_OF_MAJOR');
  const isList = (r: Response) => isApiCall(r.url(), '/student') && r.request().method() === 'GET';

  const first = page.waitForResponse(isList);
  await page.goto(`${LECTURER_URL}/department/student-management`);
  const baseRes = await first;
  expect(baseRes.status()).toBe(200);
  const baseline = await totalOf(baseRes);

  const search = page.getByLabel('Tìm kiếm sinh viên');
  for (const payload of ["' OR '1'='1", "1' UNION SELECT email FROM account -- "]) {
    const keyword = payload.trim();
    const searched = page.waitForResponse(
      (r) => isList(r) && new URL(r.url()).searchParams.get('keyword') === keyword,
    );
    await search.fill(payload);
    const res = await searched;
    const text = await res.text();
    expect(res.status(), `payload ${payload}`).toBe(200);
    expect(text).not.toMatch(LEAK_PATTERN);
    expect(await totalOf(res)).toBeLessThanOrEqual(baseline);
  }
});

// ---------------------------------------------------------------------------
// TC-SEC-168 CORS chỉ cho phép origin của 2 app FE
// ---------------------------------------------------------------------------
const SEC_168 = defineSecCase({
  id: 'TC-SEC-168',
  scenario: 'CORS does not allow an unknown origin to call the API with credentials',
  roleSession: 'Anonymous browser on another origin',
  given: 'Backend allows origins http://localhost:5173 and http://localhost:5174',
  when: 'Send a CORS preflight (OPTIONS /student/my-info) and a GET with Origin: http://evil.example; control request with Origin: http://localhost:5173',
  then: 'For http://evil.example: no Access-Control-Allow-Origin header (preflight rejected, HTTP 403); for http://localhost:5173: Access-Control-Allow-Origin equals that origin and Access-Control-Allow-Credentials is true',
  priority: 'Medium',
});

test(SEC_168.title, { annotation: SEC_168.annotation }, async ({ request }) => {
  const url = apiUrl('/student/my-info');
  const preflight = (origin: string) => request.fetch(url, {
    method: 'OPTIONS',
    headers: { Origin: origin, 'Access-Control-Request-Method': 'GET', 'Access-Control-Request-Headers': 'content-type' },
  });

  const evil = await preflight('http://evil.example');
  expect(evil.headers()['access-control-allow-origin']).toBeUndefined();
  expect(evil.status()).toBe(403);

  const evilGet = await request.get(url, { headers: { Origin: 'http://evil.example' } });
  expect(evilGet.headers()['access-control-allow-origin']).toBeUndefined();

  const ok = await preflight(LECTURER_URL);
  expect(ok.headers()['access-control-allow-origin']).toBe(LECTURER_URL);
  expect(ok.headers()['access-control-allow-credentials']).toBe('true');
});

// ---------------------------------------------------------------------------
// TC-SEC-169 Lỗi không lộ stack trace / SQL
// ---------------------------------------------------------------------------
const SEC_169 = defineSecCase({
  id: 'TC-SEC-169',
  scenario: 'Error responses do not leak stack traces, class names or SQL',
  roleSession: 'Student (logged in)',
  given: 'Student has a valid token',
  when: 'Send (1) GET /outline/my-outline?semesterId=not-a-uuid, (2) POST /topic/change-title with malformed JSON, (3) GET /e2e-not-exist',
  then: '(1) and (2) return HTTP 400, code 1006; (3) returns HTTP 404, code 1005; every body only has code/message, without stack trace, Java class names or SQL',
  priority: 'Medium',
});

test(SEC_169.title, { annotation: SEC_169.annotation }, async ({ request }) => {
  const token = await freshToken(request, 'E2E_EMAIL_STUDENT');
  const probes = [
    { name: 'sai kiểu UUID', expectStatus: 400, expectCode: 1006,
      send: () => request.get(apiUrl('/outline/my-outline?semesterId=not-a-uuid'), { headers: bearer(token) }) },
    { name: 'JSON hỏng', expectStatus: 400, expectCode: 1006,
      send: () => request.post(apiUrl('/topic/change-title'), {
        // Buffer: Playwright gửi nguyên byte; truyền chuỗi thì bị serialize thành chuỗi JSON hợp lệ
        headers: { ...bearer(token), 'Content-Type': 'application/json' }, data: Buffer.from('{"newName":'),
      }) },
    { name: 'URL không tồn tại', expectStatus: 404, expectCode: 1005,
      send: () => request.get(apiUrl('/e2e-not-exist'), { headers: bearer(token) }) },
  ];

  for (const p of probes) {
    const res = await p.send();
    const text = await res.text();
    expect(res.status(), p.name).toBe(p.expectStatus);
    expect(JSON.parse(text).code, p.name).toBe(p.expectCode);
    expect(text, p.name).not.toMatch(LEAK_PATTERN);
    // Body chỉ được có các field của APIResponse
    expect(Object.keys(JSON.parse(text)).filter((k) => !['code', 'message', 'data'].includes(k)), p.name).toEqual([]);
  }
});

// ---------------------------------------------------------------------------
// TC-SEC-170 Security header
// ---------------------------------------------------------------------------
const SEC_170 = defineSecCase({
  id: 'TC-SEC-170',
  scenario: 'API responses carry basic security headers',
  roleSession: 'Student (logged in)',
  given: 'Student has a valid token',
  when: 'Call GET /student/my-info',
  then: 'X-Content-Type-Options: nosniff; X-Frame-Options: DENY or SAMEORIGIN; Cache-Control contains no-store or no-cache',
  priority: 'Low',
});

test(SEC_170.title, { annotation: SEC_170.annotation }, async ({ request }) => {
  const token = await freshToken(request, 'E2E_EMAIL_STUDENT');
  const res = await request.get(apiUrl('/student/my-info'), { headers: bearer(token) });
  expect(res.status()).toBe(200);
  const h = res.headers();
  expect(h['x-content-type-options']).toBe('nosniff');
  expect(h['x-frame-options']).toMatch(/^(DENY|SAMEORIGIN)$/i);
  expect(h['cache-control'] ?? '').toMatch(/no-store|no-cache/i);
});

// ---------------------------------------------------------------------------
// TC-SEC-171 STOMP CONNECT không token bị từ chối
// ---------------------------------------------------------------------------
const SEC_171 = defineSecCase({
  id: 'TC-SEC-171',
  scenario: 'WebSocket STOMP CONNECT without a token is rejected',
  roleSession: 'Anonymous client (control: Student with Bearer token)',
  given: 'WebSocket endpoint /ws is reachable; the client has no access_token cookie',
  when: 'Open ws://<api>/ws and send a STOMP CONNECT frame without Authorization; control: CONNECT with Authorization: Bearer <student token>',
  then: 'Without token: server replies with an ERROR frame (or closes the connection) and never sends CONNECTED; with token: server replies CONNECTED',
  priority: 'Medium',
});

interface StompResult { frames: string[]; closed: boolean; error: string }

function stompConnect(authHeader: string | null, timeoutMs = 5000): Promise<StompResult> {
  const wsUrl = `${getApiBaseUrl().replace(/^http/, 'ws')}/ws`;
  return new Promise((resolve) => {
    const result: StompResult = { frames: [], closed: false, error: '' };
    const ws = new WebSocket(wsUrl, ['v12.stomp']);
    const done = () => { clearTimeout(timer); try { ws.close(); } catch { /* bỏ qua */ } resolve(result); };
    const timer = setTimeout(done, timeoutMs);
    ws.onopen = () => {
      const headers = ['accept-version:1.2', `host:${new URL(wsUrl).hostname}`, 'heart-beat:0,0'];
      if (authHeader) headers.push(`Authorization:${authHeader}`);
      ws.send(`CONNECT\n${headers.join('\n')}\n\n\0`);
    };
    ws.onmessage = (ev) => {
      const frame = String(ev.data);
      // Chỉ giữ dòng lệnh STOMP + header message, không giữ token
      result.frames.push(frame.split('\n').slice(0, 3).join(' | '));
      if (/^(CONNECTED|ERROR)/.test(frame)) done();
    };
    ws.onerror = () => { result.error = 'websocket error'; };
    ws.onclose = () => { result.closed = true; done(); };
  });
}

test(SEC_171.title, { annotation: SEC_171.annotation }, async ({ request }) => {
  const anonymous = await stompConnect(null);
  expect(anonymous.frames.some((f) => f.startsWith('CONNECTED')), JSON.stringify(anonymous)).toBe(false);
  expect(anonymous.frames.some((f) => f.startsWith('ERROR')) || anonymous.closed, JSON.stringify(anonymous)).toBe(true);

  const token = await freshToken(request, 'E2E_EMAIL_STUDENT');
  const authed = await stompConnect(`Bearer ${token}`);
  expect(authed.frames.some((f) => f.startsWith('CONNECTED')), 'Đối chứng có token phải CONNECTED').toBe(true);
});
