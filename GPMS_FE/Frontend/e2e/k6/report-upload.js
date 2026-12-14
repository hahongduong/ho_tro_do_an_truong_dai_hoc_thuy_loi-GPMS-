// TC-PERF-007 — Nhiều sinh viên nộp báo cáo Final 5MB cùng lúc (POST /report/submit), 1 → 5 → 10 VU.
// Mỗi VU là 1 tài khoản sinh viên riêng (E2E_EMAIL_STUDENT_1..10), mỗi stage mỗi tài khoản nộp đúng 1 lần,
// tất cả cùng bắt đầu một lúc. Thiếu tài khoản cho stage nào thì stage đó Fail (không dùng lại tài khoản).
// TẠO DỮ LIỆU THẬT: file trên Cloudinary + bản ghi thesis_final_report/history → user dọn tay sau khi chạy
// (teardown/summary in ra các STUDENT_<n> đã nộp thành công, không in email).
// Trước khi chạy: node scripts/make-nfr-fixtures.mjs (tạo k6/fixtures/E2E_NFR_Report5MB.pdf).
// Chạy: node scripts/run-k6.mjs k6/report-upload.js
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';
import { Counter, Rate } from 'k6/metrics';
import {
  apiBase, authHeaders, buildSummary, isApiOk, login, readEmail, SMOKE, stageNamesOf, stageThresholds,
} from './lib/nfr.js';

const LEVELS = [1, 5, 10];
const MAX_ACCOUNTS = 10;
const P95_MS = 10000;
const FILE_NAME = 'E2E_NFR_Report5MB.pdf';
const FILE = open(`./fixtures/${FILE_NAME}`, 'b');

const errors = new Rate('nfr_errors');
const submitted = new Counter('nfr_submitted');

function scenarios() {
  if (SMOKE) {
    return { smoke: { executor: 'per-vu-iterations', vus: 1, iterations: 1, maxDuration: '2m', tags: { stage: 'smoke' } } };
  }
  // Mỗi stage: N VU, mỗi VU 1 lần nộp, cùng xuất phát; stage sau cách stage trước 2 phút 15 giây
  const s = {};
  LEVELS.forEach((vus, i) => {
    s[`vu_${vus}`] = {
      executor: 'per-vu-iterations',
      vus,
      iterations: 1,
      startTime: `${i * 135}s`,
      maxDuration: '2m',
      tags: { stage: String(vus) },
    };
  });
  return s;
}

const accountThresholds = {};
for (let n = 1; n <= MAX_ACCOUNTS; n++) {
  // Chỉ để summary có số lần nộp thành công theo từng tài khoản (luôn đạt)
  accountThresholds[`nfr_submitted{account:STUDENT_${n}}`] = ['count>=0'];
}

export const options = {
  scenarios: scenarios(),
  thresholds: { ...stageThresholds(stageNamesOf(LEVELS), P95_MS, 'nfr_errors'), ...accountThresholds },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)'],
};

export function setup() {
  // tokens[i] ứng với E2E_EMAIL_STUDENT_<i+1>; tài khoản chưa cấu hình → null
  const tokens = [];
  for (let n = 1; n <= MAX_ACCOUNTS; n++) {
    tokens.push(readEmail(`E2E_EMAIL_STUDENT_${n}`) ? login(`E2E_EMAIL_STUDENT_${n}`) : null);
  }
  const configured = tokens.filter(Boolean).length;
  const need = SMOKE ? 1 : Math.max(...LEVELS);
  if (configured < need) {
    console.warn(`[TC-PERF-007] Mới cấu hình ${configured}/${need} tài khoản E2E_EMAIL_STUDENT_1..${need}; stage thiếu tài khoản sẽ Fail`);
  }
  return { tokens };
}

export default function (data) {
  // Thứ tự lần lặp trong stage (0..N-1) → tài khoản STUDENT_<idx+1>, mỗi tài khoản 1 lần/stage
  const idx = exec.scenario.iterationInTest;
  const account = `STUDENT_${idx + 1}`;
  const token = data.tokens[idx];
  if (!token) {
    errors.add(true, { account });
    console.warn(`[TC-PERF-007] Thiếu tài khoản ${account} cho stage ${exec.scenario.name}`);
    return;
  }

  const res = http.post(`${apiBase()}/report/submit`, {
    file: http.file(FILE, FILE_NAME, 'application/pdf'),
  }, {
    headers: authHeaders(token),
    tags: { name: 'POST /report/submit', account },
    timeout: '60s',
  });
  const ok = isApiOk(res);
  errors.add(!ok, { account });
  if (ok) submitted.add(1, { account });
  check(res, { 'submit 200/1000': () => ok });
  if (!ok) {
    let code = '-';
    try { code = res.json('code'); } catch (_) { /* bỏ qua */ }
    console.warn(`[TC-PERF-007] ${account} nộp thất bại: HTTP ${res.status}, code ${code}`);
  }
}

function submittedAccounts(data) {
  const list = [];
  for (let n = 1; n <= MAX_ACCOUNTS; n++) {
    const m = data.metrics[`nfr_submitted{account:STUDENT_${n}}`];
    const c = m ? m.values.count : 0;
    if (c > 0) list.push({ n, c });
  }
  return list;
}

/** Tóm tắt tài khoản đã nộp, ví dụ "18 uploads, STUDENT_1–STUDENT_10". */
function cleanupText(list) {
  if (!list.length) return 'none';
  const total = list.reduce((s, x) => s + x.c, 0);
  const consecutive = list.every((x, i) => x.n === i + 1);
  const names = consecutive && list.length > 1 ? `STUDENT_1–STUDENT_${list.length}` : list.map((x) => `STUDENT_${x.n}`).join(', ');
  return `${total} upload${total > 1 ? 's' : ''}, ${names}`;
}

export function teardown() {
  console.log('[TC-PERF-007] Cần dọn tay: file trên Cloudinary + bản ghi thesis_final_report/history của các tài khoản E2E_EMAIL_STUDENT_<n> đã nộp (xem dòng "To clean up" trong summary)');
}

export function handleSummary(data) {
  return buildSummary(data, {
    id: 'TC-PERF-007',
    scenario: 'Concurrent 5MB final report uploads POST /report/submit, 1 → 5 → 10 VU, one student account per VU',
    target: '1 → 5 → 10 VU, p95 < 10 s, error rate < 1% per stage',
    levels: LEVELS,
    errorMetric: 'nfr_errors',
    p95Ms: P95_MS,
    extraNotes: (d) => {
      const list = submittedAccounts(d);
      return [
        '5MB PDF, 1 upload per account per stage; upload via BE to Cloudinary (free plan), network-dependent',
        `To clean up: ${cleanupText(list)}`,
      ];
    },
  });
}
