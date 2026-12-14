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
