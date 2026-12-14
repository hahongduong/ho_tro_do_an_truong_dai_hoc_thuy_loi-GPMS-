import { chromium, request as playwrightRequest } from '@playwright/test';
import dotenv from 'dotenv';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { buildAccessTokenCookie, getApiBaseUrl, loginPostman } from './api';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const E2E_ROOT = path.resolve(__dirname, '..');

// optional: role phụ, thiếu email hoặc đăng nhập lỗi thì ghi phiên rỗng và chạy tiếp
const ROLES: Array<{ key: string; envVar: string; fileName: string; optional?: boolean }> = [
  { key: 'ADMIN', envVar: 'E2E_EMAIL_ADMIN', fileName: 'admin.json' },
  { key: 'HEAD_OF_MAJOR', envVar: 'E2E_EMAIL_HEAD_OF_MAJOR', fileName: 'head_of_major.json' },
  { key: 'SUPERVISOR', envVar: 'E2E_EMAIL_SUPERVISOR', fileName: 'supervisor.json' },
  { key: 'STUDENT', envVar: 'E2E_EMAIL_STUDENT', fileName: 'student.json' },
  { key: 'EXAMINER', envVar: 'E2E_EMAIL_EXAMINER', fileName: 'examiner.json', optional: true },
  { key: 'COMMENTING_LECTURER', envVar: 'E2E_EMAIL_COMMENTING_LECTURER', fileName: 'commenting_lecturer.json', optional: true },
  { key: 'SECRETARY', envVar: 'E2E_EMAIL_SECRETARY', fileName: 'secretary.json', optional: true },
  { key: 'CHAIRPERSON', envVar: 'E2E_EMAIL_CHAIRPERSON', fileName: 'chairperson.json', optional: true },
  { key: 'COUNCIL_MEMBER', envVar: 'E2E_EMAIL_COUNCIL_MEMBER', fileName: 'council_member.json', optional: true },
];

export default async function globalSetup(): Promise<void> {
  dotenv.config({ path: path.join(E2E_ROOT, '.env.e2e') });

  const apiUrl = getApiBaseUrl();
  const authDir = path.join(E2E_ROOT, '.auth');
  fs.mkdirSync(authDir, { recursive: true });

  const apiContext = await playwrightRequest.newContext();
  const browser = await chromium.launch();

  try {
    for (const role of ROLES) {
      const email = process.env[role.envVar]?.trim();
      const authFile = path.join(authDir, role.fileName);
      const writeEmptyState = () =>
        fs.writeFileSync(authFile, JSON.stringify({ cookies: [], origins: [] }, null, 2), 'utf8');
      if (!email) {
        console.warn(`[global-setup] Bỏ qua role ${role.key} vì ${role.envVar} đang trống.`);
        if (role.optional) writeEmptyState();
        continue;
      }

      let loginResult;
      try {
        loginResult = await loginPostman(apiContext, email);
      } catch (error) {
        if (!role.optional) throw error;
        console.warn(`[global-setup] Không thể đăng nhập role ${role.key}: ${(error as Error).message}`);
        writeEmptyState();
        continue;
      }
      const context = await browser.newContext();
      try {
        await context.addCookies([buildAccessTokenCookie(loginResult.token, apiUrl)]);
        await context.storageState({ path: authFile });
      } finally {
        await context.close();
      }
    }
  } finally {
    await browser.close();
    await apiContext.dispose();
  }
}
