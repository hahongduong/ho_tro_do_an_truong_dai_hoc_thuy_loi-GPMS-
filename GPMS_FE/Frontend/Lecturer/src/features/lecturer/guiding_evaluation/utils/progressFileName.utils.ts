import { saveBlob } from '@/shared/utils'
import { extractProgressFileName, isSafeProgressFileUrl } from '../services/guidingEvaluation.service'

// BE (CloudinaryService) lưu tên file dạng "<uuid>_<tên gốc>.<đuôi>" hoặc "<uuid>.<đuôi>"
const UUID_PREFIX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}_?/i

/** Tên file gọn để hiển thị/tải về: bỏ tiền tố uuid, mất tên gốc thì dùng `fallback` + đuôi file */
export function getCleanProgressFileName(fileUrl: string | null | undefined, fallback: string): string {
  const rawName = extractProgressFileName(fileUrl, '')
  const name = rawName.replace(UUID_PREFIX, '')
  if (!name) return fallback
  return name.startsWith('.') ? `${fallback}${name}` : name
}

/** Tải file về máy với tên đã cắt gọn; tải lỗi (vd. bị chặn CORS) thì mở file ở tab mới */
export async function downloadProgressFileAs(fileUrl: string, filename: string): Promise<void> {
  if (!isSafeProgressFileUrl(fileUrl)) return
  try {
    const res = await fetch(fileUrl)
    if (!res.ok) throw new Error('Download failed')
    saveBlob({ blob: await res.blob(), filename })
  } catch {
    window.open(fileUrl, '_blank', 'noopener,noreferrer')
  }
}
