// TC-PERF-006 — API danh sách tài khoản sinh viên của Admin (GET /student/account, màn admin/accounts-students) dưới tải 50 → 100 → 200 VU.
// Mỗi vòng lặp lấy 1 trang (page ngẫu nhiên 0–2, size 10, như giao diện), nghỉ 1–3 s.
// Tất cả VU dùng chung token của E2E_EMAIL_ADMIN (cần quyền VIEW_ACCOUNT, chỉ đọc).
// Chạy: node scripts/run-k6.mjs k6/student-account-list.js   (smoke: thêm --smoke)
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate } from 'k6/metrics';
import {
  apiBase, authHeaders, buildSummary, isApiOk, login, rampScenarios, stageNamesOf, stageThresholds,
} from './lib/nfr.js';

const LEVELS = [50, 100, 200];
const P95_MS = 2000;
const errors = new Rate('nfr_errors');

export const options = {
  scenarios: rampScenarios(LEVELS),
  thresholds: stageThresholds(stageNamesOf(LEVELS), P95_MS, 'nfr_errors'),
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)'],
};

export function setup() {
  return { token: login('E2E_EMAIL_ADMIN') };
}

export default function (data) {
  const page = Math.floor(Math.random() * 3);
  const res = http.get(`${apiBase()}/student/account?page=${page}&size=10`, {
    headers: authHeaders(data.token),
    tags: { name: 'GET /student/account' },
  });
  const ok = isApiOk(res);
  errors.add(!ok);
  check(res, { '/student/account 200/1000': () => ok });
  sleep(1 + Math.random() * 2);
}

export function handleSummary(data) {
  return buildSummary(data, {
    id: 'TC-PERF-006',
    scenario: 'Admin student account list API GET /student/account under 50 → 100 → 200 concurrent users',
    target: '50 → 100 → 200 VU, p95 < 2 s, error rate < 1% per stage',
    levels: LEVELS,
    errorMetric: 'nfr_errors',
    p95Ms: P95_MS,
    extraNotes: () => [
      'All VUs share 1 Admin test account; 1–3 s pause per iteration',
    ],
  });
}
