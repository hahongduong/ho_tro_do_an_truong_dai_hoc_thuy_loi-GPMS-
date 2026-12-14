export type StudentDocumentType = 'report' | 'outline' | 'tracking' | 'plagiarism'

const DOCUMENT_SUFFIX_MAP: Record<StudentDocumentType, string> = {
  report: 'Baocao',
  outline: 'Decuong',
  tracking: 'PTDHD',
  plagiarism: 'PKQTL',
}

/**
 * Chuẩn hóa tên sinh viên tiếng Việt sang dạng không dấu, nối bằng dấu gạch dưới.
 * VD: "Phạm Thái An" -> "Pham_Thai_An", "Đặng Minh Đức" -> "Dang_Minh_Duc"
 */
export function normalizeStudentNameForFile(studentName?: string | null): string {
  if (!studentName) return ''
  return studentName
    .trim()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .replace(/[^A-Za-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
}

/**
 * Format tên hiển thị file trên màn hình giảng viên:
 * - Báo cáo: `Pham_Thai_An_Baocao`
 * - Đề cương: `Pham_Thai_An_Decuong`
 * - Phiếu theo dõi hướng dẫn: `Pham_Thai_An_PTDHD`
 * - Phiếu kết quả kiểm tra trùng lặp: `Pham_Thai_An_PKQTL`
 */
export function formatStudentDocumentDisplayName(
  studentName: string | null | undefined,
  type: StudentDocumentType,
  fallback = 'Sinh_vien',
): string {
  const normalizedName = normalizeStudentNameForFile(studentName) || fallback
  return `${normalizedName}_${DOCUMENT_SUFFIX_MAP[type]}`
}

/**
 * Tách phần mở rộng từ URL/tên file (xử lý cả trường hợp Cloudinary lặp đuôi như `.pdf.pdf`).
 */
export function extractDocumentExtension(fileUrl?: string | null): string {
  if (!fileUrl) return ''
  const cleanUrl = fileUrl.trim().split('?')[0].split('#')[0]
  const lastSegment = cleanUrl.split('/').filter(Boolean).pop() ?? ''
  if (!lastSegment) return ''
  let decoded = lastSegment
  try {
    decoded = decodeURIComponent(lastSegment)
  } catch {
    decoded = lastSegment
  }
  const deduped = decoded.replace(/(\.[A-Za-z0-9]+)\1+$/i, '$1')
  const dotIdx = deduped.lastIndexOf('.')
  if (dotIdx <= 0 || dotIdx === deduped.length - 1) return ''
  const ext = deduped.slice(dotIdx + 1)
  return /^[A-Za-z0-9]{1,10}$/.test(ext) ? ext : ''
}

/**
 * Tên file dùng khi tải về máy (giữ phần mở rộng gốc nếu có).
 * VD: `Pham_Thai_An_Baocao.pdf`
 */
export function formatStudentDocumentDownloadName(
  studentName: string | null | undefined,
  type: StudentDocumentType,
  fileUrl?: string | null,
  defaultExtension?: string,
): string {
  const baseName = formatStudentDocumentDisplayName(studentName, type)
  const ext = extractDocumentExtension(fileUrl) || defaultExtension || ''
  return ext ? `${baseName}.${ext.replace(/^\./, '')}` : baseName
}
