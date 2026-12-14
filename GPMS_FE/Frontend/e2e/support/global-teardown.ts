import { closeDb } from './db';

export default async function globalTeardown(): Promise<void> {
  await closeDb();
}
