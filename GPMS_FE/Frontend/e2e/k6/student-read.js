// TC-PERF-005 — API đọc của sinh viên dưới tải 50 → 100 → 200 VU đồng thời.
// Mỗi vòng lặp: GET /student/my-info, GET /notification, GET /report/my-report, nghỉ 1–3 s (mô phỏng người dùng).
// Tất cả VU dùng chung token của E2E_EMAIL_STUDENT (chỉ đọc, không ghi dữ liệu).
// Chạy: node scripts/run-k6.mjs k6/student-read.js   (smoke: thêm --smoke)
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
  return { token: login('E2E_EMAIL_STUDENT') };
}

const ENDPOINTS = ['/student/my-info', '/notification', '/report/my-report'];

export default function (data) {
  const base = apiBase();
  const params = { headers: authHeaders(data.token) };
  for (const path of ENDPOINTS) {
    const res = http.get(`${base}${path}`, { ...params, tags: { name: `GET ${path}` } });
    const ok = isApiOk(res);
    errors.add(!ok);
    check(res, { [`${path} 200/1000`]: () => ok });
  }
  sleep(1 + Math.random() * 2);
}

export function handleSummary(data) {
  return buildSummary(data, {
    id: 'TC-PERF-005',
    scenario: 'Student read APIs (/student/my-info, /notification, /report/my-report) under 50 → 100 → 200 concurrent users',
    target: '50 → 100 → 200 VU, p95 < 2 s, error rate < 1% per stage',
    levels: LEVELS,
    errorMetric: 'nfr_errors',
    p95Ms: P95_MS,
    extraNotes: () => [
      'All VUs share 1 Student test account; 1–3 s pause per iteration',
    ],
  });
}
