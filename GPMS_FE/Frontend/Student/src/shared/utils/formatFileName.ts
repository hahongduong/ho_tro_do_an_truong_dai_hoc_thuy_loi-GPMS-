export type StudentDocumentType = 'report' | 'outline' | 'tracking' | 'plagiarism'

const DOCUMENT_SUFFIX_MAP: Record<StudentDocumentType, string> = {
  report: 'Baocao',
  outline: 'Decuong',
  tracking: 'PTDHD',
  plagiarism: 'PKQTL',
}

/**
 * Chuyển họ tên sinh viên thành tên tệp hiển thị không dấu, không kèm phần mở rộng.
 * Ví dụ: "Phạm Thái An" → "Pham Thai An".
 */
export function formatStudentSubmittedFileName(
  studentName?: string | null,
  fallback: string = '',
): string {
  const normalized = String(studentName ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .replace(/\s+/g, ' ')
    .trim()
  return normalized || fallback
}

/**
 * Chuẩn hóa tên file hiển thị theo quy chuẩn:
 * - Báo cáo: `Pham_Thai_An_Baocao`
 * - Đề cương: `Pham_Thai_An_Decuong`
 * - Phiếu theo dõi hướng dẫn: `Pham_Thai_An_PTDHD`
 * - Phiếu kết quả kiểm tra trùng lặp: `Pham_Thai_An_PKQTL`
 */
export function formatStudentDocumentDisplayName(
  studentName: string | null | undefined,
  type: StudentDocumentType,
  fallback: string = '',
): string {
  const normalizedName = String(studentName ?? '')
    .trim()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .replace(/[^A-Za-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')

  if (!normalizedName) return fallback
  return `${normalizedName}_${DOCUMENT_SUFFIX_MAP[type]}`
}
