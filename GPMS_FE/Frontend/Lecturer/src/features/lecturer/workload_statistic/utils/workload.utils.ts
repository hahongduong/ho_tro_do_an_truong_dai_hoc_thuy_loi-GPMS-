import type { WorkloadAmount, WorkloadCoefficients } from '../types'

const hoursFormatter = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 })

/** 93.3 → "93,3" */
export function formatHours(value: number | null | undefined): string {
  return hoursFormatter.format(value ?? 0)
}

/** Công thức hiển thị, lấy hệ số từ BE: "HĐA × 14 + CT × 0,3 + ..." */
export function workloadFormula(c: WorkloadCoefficients): string {
  const f = formatHours
  return `Tổng giờ = HĐA × ${f(c.supervising)} + CT × ${f(c.chairperson)} + TK × ${f(c.secretary)} + UV × ${f(c.councilMember)} + (PB1 + PB2) × ${f(c.examiner)}`
}

/** Các cột số lượng theo thứ tự file Excel mẫu */
export const WORKLOAD_COUNT_COLUMNS: Array<{
  key: keyof WorkloadAmount
  label: string
  title: string
}> = [
  { key: 'supervisedCount', label: 'HĐA', title: 'Số đồ án hướng dẫn (kể cả đồng hướng dẫn)' },
  { key: 'chairpersonCount', label: 'CT', title: 'Số sinh viên bảo vệ ở hội đồng làm Chủ tịch' },
  { key: 'secretaryCount', label: 'TK', title: 'Số sinh viên bảo vệ ở hội đồng làm Thư ký' },
  { key: 'councilMemberCount', label: 'UV', title: 'Số sinh viên bảo vệ ở hội đồng làm Ủy viên' },
  { key: 'examiner1Count', label: 'PB1', title: 'Số đồ án phản biện với vai trò GVPB 1' },
  { key: 'examiner2Count', label: 'PB2', title: 'Số đồ án phản biện với vai trò GVPB 2' },
]
