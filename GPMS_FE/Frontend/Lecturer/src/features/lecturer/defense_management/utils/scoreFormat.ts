/** Điểm 1 chữ số thập phân, dấu phẩy kiểu Việt Nam: 7.9 -> "7,9"; null -> "—" */
export function formatScoreVi(score: number | null | undefined): string {
  if (score === null || score === undefined || Number.isNaN(score)) return '—'
  return score.toFixed(1).replace('.', ',')
}

/** Tìm sinh viên theo tên, MSSV, tên đề tài (không phân biệt hoa thường) */
export function matchesStudentSearch(
  query: string,
  item: { studentName: string; studentCode: string; topicName?: string | null },
): boolean {
  const q = query.trim().toLowerCase()
  if (!q) return true
  return (
    item.studentName.toLowerCase().includes(q) ||
    item.studentCode.toLowerCase().includes(q) ||
    (item.topicName ?? '').toLowerCase().includes(q)
  )
}
