// Khai báo kiểu cho scripts/make-nfr-fixtures.mjs (dùng trong spec TypeScript)
export const FIXTURE_NAME: string;
export const FIXTURE_SIZE: number;
export const FIXTURE_PATH: string;
export function buildPdf(totalBytes?: number): Buffer;
export function ensurePdfFixture(): string;
