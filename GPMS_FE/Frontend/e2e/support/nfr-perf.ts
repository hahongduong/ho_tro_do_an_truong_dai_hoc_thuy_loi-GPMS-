import { expect, type Page, type Response } from '@playwright/test';
import { MACHINE_NOTE, median, recordPerf } from './nfr-case';
import { nextFrame } from './nfr-session';

/**
 * Đo thời gian tải trang N lần (mặc định 5), mỗi lần đi từ lúc bắt đầu điều hướng đến mốc
 * "trang đã dùng được": nhận xong API danh sách chính + phần tử chính hiển thị + 1 khung hình.
 * Không dùng 'networkidle' vì luồng SSE thông báo không bao giờ rảnh.
 * Ghi bằng chứng TRƯỚC khi expect để case Fail vẫn có số liệu.
 */
export interface PageLoadCase {
  id: string;
  scenario: string;
  url: string;
  /** Mô tả mốc dừng đo, ghi vào Notes */
  milestone: string;
  isMainApi: (r: Response) => boolean;
  /** Phần tử phải hiển thị sau khi API trả về */
  ready: (page: Page) => ReturnType<Page['locator']>;
  runs?: number;
  targetMs?: number;
}

export async function measurePageLoad(page: Page, c: PageLoadCase): Promise<void> {
  const runs = c.runs ?? 5;
  const targetMs = c.targetMs ?? 2000;
  const samples: number[] = [];
  const apiStatus: number[] = [];

  for (let i = 0; i < runs; i++) {
    // Về trang trắng để lần đo sau tải lại toàn bộ ứng dụng (cache HTTP của trình duyệt vẫn giữ)
    await page.goto('about:blank');
    const start = Date.now();
    const api = page.waitForResponse(c.isMainApi, { timeout: 30_000 });
    await page.goto(c.url, { waitUntil: 'commit' });
    const res = await api;
    apiStatus.push(res.status());
    await expect(c.ready(page)).toBeVisible({ timeout: 30_000 });
    await nextFrame(page);
    samples.push(Date.now() - start);
  }

  const med = median(samples);
  const okApi = apiStatus.every((s) => s === 200);
  recordPerf({
    id: c.id,
    scenario: c.scenario,
    tool: 'Playwright (Chromium); stop point chosen with Chrome DevTools MCP',
    target: `< ${targetMs / 1000} s (median of ${runs} loads)`,
    actual: `${(med / 1000).toFixed(2)} s (median); min ${(Math.min(...samples) / 1000).toFixed(2)} s, max ${(Math.max(...samples) / 1000).toFixed(2)} s`,
    status: med < targetMs && okApi ? 'Pass' : 'Fail',
    notes: [
      `${runs} loads: ${samples.join(', ')} ms`,
      `Stop point: ${c.milestone}`,
      okApi ? '' : `Main API HTTP status: ${apiStatus.join(', ')}`,
      MACHINE_NOTE,
    ].filter(Boolean).join('\n'),
    samplesMs: samples,
  });

  expect(apiStatus.every((s) => s === 200), `Main API HTTP status: ${apiStatus.join(', ')}`).toBe(true);
  expect(med).toBeLessThan(targetMs);
}
