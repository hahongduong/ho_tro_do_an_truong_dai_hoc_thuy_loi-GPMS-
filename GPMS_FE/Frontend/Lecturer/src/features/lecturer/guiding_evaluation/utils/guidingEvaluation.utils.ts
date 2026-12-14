import type { GuidingEvaluationItem } from '../types/guidingEvaluation.types'

export function hasTrackingFile(
  item: Pick<GuidingEvaluationItem, 'progressReport' | 'fileName'>,
): boolean {
  return Boolean(item.progressReport || (item.fileName && item.fileName.trim()))
}

export function isEvaluationCompleted(
  item: Pick<GuidingEvaluationItem, 'progressReport' | 'fileName'>,
): boolean {
  return hasTrackingFile(item)
}

// Tên file trên Cloudinary có dạng "<uuid>_<tên>.<đuôi>" (đôi khi bị lặp đuôi: ".pdf.pdf").
// Chỉ dùng để hiển thị cho gọn: bỏ tiền tố uuid và đuôi bị lặp.
const UUID_PREFIX =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}_/i

export function toDisplayFileName(name: string): string {
  const cleaned = name
    .replace(UUID_PREFIX, '')
    .replace(/(\.[a-z0-9]+)\1+$/i, '$1')
  return cleaned || name
}
