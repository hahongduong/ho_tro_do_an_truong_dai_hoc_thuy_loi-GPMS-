// Tiện ích dùng chung cho các script k6 của báo cáo 5.4 Performance.
// - Đăng nhập bằng POST /login-postman trong setup() (email lấy từ biến môi trường, KHÔNG in ra log).
// - Tạo kịch bản theo từng mức tải (stage) nối tiếp nhau, mỗi stage gắn tag `stage` để đặt ngưỡng riêng.
// - handleSummary ghi file bằng chứng <id>.json (cùng dạng recordPerf của Playwright) + <id>_summary.json.
import http from 'k6/http';

export const SMOKE = __ENV.NFR_SMOKE === '1';

export const MACHINE_NOTE =
  'Localhost; all components on one laptop (i5-10300H, 16GB RAM)';

export function apiBase() {
  const raw = (__ENV.E2E_API_URL || '').trim();
  if (!raw) throw new Error('Chưa cấu hình E2E_API_URL (chạy qua scripts/run-k6.mjs để nạp .env.e2e)');
  const base = raw.replace(/\/+$/, '');
  // Chỉ cho chạy trên máy local, tránh vô tình tạo tải lên môi trường thật
  if (!/^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:\d+)?$/i.test(base)) {
    throw new Error('E2E_API_URL phải là localhost khi chạy k6 NFR');
  }
  return base;
}

export function readEmail(envVar) {
  const v = (__ENV[envVar] || '').trim();
  return v || null;
}

/** Đăng nhập, trả token. Không log email/token; lỗi chỉ nêu tên biến môi trường. */
export function login(envVar) {
  const email = readEmail(envVar);
  if (!email) throw new Error(`Chưa cấu hình ${envVar}`);
  const res = http.post(`${apiBase()}/login-postman`, email, {
    headers: { 'Content-Type': 'text/plain' },
    tags: { name: 'setup-login' },
  });
  let body = {};
  try { body = res.json(); } catch (_) { /* bỏ qua */ }
  if (res.status !== 200 || body.code !== 1000 || !body.data || !body.data.token) {
    throw new Error(`Đăng nhập ${envVar} thất bại: HTTP ${res.status}, code ${body.code}`);
  }
  return body.data.token;
}

export function authHeaders(token) {
  return { Authorization: `Bearer ${token}` };
}

/** Thân phản hồi đúng chuẩn APIResponse thành công (HTTP 200, code 1000). */
export function isApiOk(res) {
  if (res.status !== 200) return false;
  try { return res.json('code') === 1000; } catch (_) { return false; }
}

/**
 * Tạo các scenario ramping-vus nối tiếp nhau: mỗi mức tải tăng dần → giữ → giảm về 0,
 * stage sau chỉ bắt đầu khi stage trước đã kết thúc (có khoảng nghỉ).
 * Ở chế độ smoke (NFR_SMOKE=1): 1 VU, 1 vòng lặp.
 */
export function rampScenarios(levels, { rampUp = '30s', hold = '1m', rampDown = '10s', gapSec = 15 } = {}) {
  if (SMOKE) {
    return { smoke: { executor: 'per-vu-iterations', vus: 1, iterations: 1, maxDuration: '1m', tags: { stage: 'smoke' } } };
  }
  const toSec = (d) => (d.endsWith('m') ? Number(d.slice(0, -1)) * 60 : Number(d.replace(/s$/, '')));
  const stageSec = toSec(rampUp) + toSec(hold) + toSec(rampDown) + 10; // + gracefulRampDown
  const scenarios = {};
  levels.forEach((vus, i) => {
    scenarios[`vu_${vus}`] = {
      executor: 'ramping-vus',
      startVUs: 0,
      startTime: `${i * (stageSec + gapSec)}s`,
      stages: [
        { duration: rampUp, target: vus },
        { duration: hold, target: vus },
        { duration: rampDown, target: 0 },
      ],
      gracefulRampDown: '10s',
      tags: { stage: String(vus) },
    };
  });
  return scenarios;
}

/** Ngưỡng cho từng stage: p95 thời gian phản hồi, tỉ lệ lỗi (HTTP lỗi hoặc code ≠ 1000), có request. */
export function stageThresholds(stageNames, p95Ms, errorMetric) {
  const t = {
    // Dừng sớm nếu hệ thống sập hẳn (> 50% lỗi) để không tiếp tục dồn tải
    [errorMetric]: [{ threshold: 'rate<0.5', abortOnFail: true, delayAbortEval: '20s' }],
  };
  for (const s of stageNames) {
    t[`http_req_duration{stage:${s}}`] = [`p(95)<${p95Ms}`];
    t[`${errorMetric}{stage:${s}}`] = ['rate<0.01'];
    t[`http_reqs{stage:${s}}`] = ['count>0'];
  }
  return t;
}

export function stageNamesOf(levels) {
  return SMOKE ? ['smoke'] : levels.map(String);
}

function fmtMs(v) {
  return v === undefined || v === null || Number.isNaN(v) ? '-' : `${(v / 1000).toFixed(2)} s`;
}

function thresholdsOk(metric) {
  if (!metric || !metric.thresholds) return true;
  return Object.values(metric.thresholds).every((x) => x.ok);
}

function today() {
  const d = new Date();
  const p = (v) => String(v).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

/**
 * Dựng kết quả cho từng stage và trả object cho handleSummary.
 * extraNotes: (data) => string[] thêm vào Notes (ví dụ danh sách tài khoản đã nộp).
 */
export function buildSummary(data, { id, scenario, target, levels, errorMetric, p95Ms, extraNotes }) {
  const stages = stageNamesOf(levels);
  const perStage = stages.map((s) => {
    const dur = data.metrics[`http_req_duration{stage:${s}}`];
    const err = data.metrics[`${errorMetric}{stage:${s}}`];
    const reqs = data.metrics[`http_reqs{stage:${s}}`];
    const p95 = dur ? dur.values['p(95)'] : undefined;
    const errRate = err ? err.values.rate : undefined;
    const count = reqs ? reqs.values.count : 0;
    const ok = Boolean(dur) && count > 0 && thresholdsOk(dur) && thresholdsOk(err) && thresholdsOk(reqs);
    return { stage: s, p95, avg: dur ? dur.values.avg : undefined, max: dur ? dur.values.max : undefined, errRate, count, ok };
  });
  const guard = data.metrics[errorMetric];
  const aborted = Boolean(guard && guard.thresholds && guard.thresholds['rate<0.5'] && !guard.thresholds['rate<0.5'].ok);
  const allOk = perStage.every((x) => x.ok) && !aborted;

  const actual = perStage
    .map((x) => `${x.stage === 'smoke' ? 'smoke' : `${x.stage} VU`}: p95 ${fmtMs(x.p95)}, error ${x.errRate === undefined ? '-' : `${(x.errRate * 100).toFixed(2)}%`}`)
    .join('; ');
  const notes = [
    `Requests per stage: ${perStage.map((x) => x.count).join(' / ')}; error = HTTP ≠ 200 or code ≠ 1000`,
    aborted ? 'Aborted early: error rate > 50% (abortOnFail)' : '',
    perStage.some((x) => x.count === 0) ? 'A stage has 0 requests (setup login failed or test stopped early)' : '',
    ...(extraNotes ? extraNotes(data) : []),
    MACHINE_NOTE,
  ].filter(Boolean).join('\n');

  const round = Number.parseInt(__ENV.NFR_ROUND || '1', 10) || 1;
  const record = {
    id,
    scenario,
    tool: 'k6',
    target,
    actual,
    status: allOk ? 'Pass' : 'Fail',
    notes,
    round,
    tester: (__ENV.NFR_TESTER || '').trim(),
    date: today(),
    recordedAt: new Date().toISOString(),
  };

  const text = `\n[${id}] ${record.status} — ${actual}\n${notes}\n`;
  if (SMOKE) {
    // Smoke chỉ để kiểm tra script, không ghi bằng chứng vào báo cáo
    return { stdout: `${text}\n[smoke] Không ghi file bằng chứng.\n` };
  }
  const outDir = (__ENV.NFR_OUT_DIR || '').trim().replace(/[\\/]+$/, '');
  if (!outDir) throw new Error('Thiếu NFR_OUT_DIR (chạy qua scripts/run-k6.mjs)');
  const dir = `${outDir}/Performance/evidence/round${round}`;
  return {
    stdout: text,
    [`${dir}/${id}.json`]: JSON.stringify(record, null, 2),
    [`${dir}/${id}_summary.json`]: JSON.stringify(data, null, 2),
  };
}
