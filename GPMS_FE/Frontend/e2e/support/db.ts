import mysql from 'mysql2/promise';

let pool: mysql.Pool | null = null;

function getPool(): mysql.Pool {
  if (!pool) {
    const host = process.env.E2E_DB_HOST;
    const database = process.env.E2E_DB_NAME;
    const user = process.env.E2E_DB_USER;
    if (!host || !database || !user) {
      throw new Error('Chưa cấu hình kết nối DB (E2E_DB_HOST, E2E_DB_NAME, E2E_DB_USER trong .env.e2e)');
    }
    pool = mysql.createPool({
      host,
      port: Number(process.env.E2E_DB_PORT ?? 3306),
      database,
      user,
      password: process.env.E2E_DB_PASSWORD,
      connectionLimit: 2,
    });
  }
  return pool;
}

/**
 * Chỉ cho phép chạy câu lệnh SELECT để đối chiếu dữ liệu sau thao tác trên giao diện.
 * Tạo và dọn dữ liệu phải đi qua API.
 */
export async function dbSelect<T = any>(sql: string, params: unknown[] = []): Promise<T[]> {
  if (!/^\s*select\b/i.test(sql)) {
    throw new Error('support/db.ts chỉ cho phép câu SELECT');
  }
  const [rows] = await getPool().query(sql, params);
  return rows as T[];
}

export async function closeDb(): Promise<void> {
  if (pool) {
    await pool.end();
    pool = null;
  }
}
