/** Số lượng từng đầu việc và giờ quy đổi (BE: WorkloadAmountResponse) */
export interface WorkloadAmount {
  /** HĐA: số đồ án hướng dẫn (GVHD chính + đồng hướng dẫn) */
  supervisedCount: number
  /** Số SV bảo vệ ở hội đồng với vai trò Chủ tịch / Thư ký / Ủy viên */
  chairpersonCount: number
  secretaryCount: number
  councilMemberCount: number
  /** Số đồ án phản biện với vai trò GVPB 1 / GVPB 2 */
  examiner1Count: number
  examiner2Count: number
  supervisingHours: number
  councilHours: number
  examinerHours: number
  totalHours: number
}

/** Hệ số quy đổi giờ do BE trả về */
export interface WorkloadCoefficients {
  supervising: number
  chairperson: number
  secretary: number
  councilMember: number
  examiner: number
}

export interface TeacherWorkload {
  teacherPublicId: string
  email: string
  fullName: string
  /** Bộ môn của giáo viên (mã ngành); giáo viên ngoài trường không có mã */
  departmentCode?: string | null
  departmentName?: string | null
  workload: WorkloadAmount
}

export interface MajorWorkload {
  majorPublicId?: string | null
  majorCode?: string | null
  majorName?: string | null
  workload: WorkloadAmount
}

/** GET /statistic/workload/me */
export interface MyWorkloadResponse {
  semesterPublicId: string
  semesterName: string
  coefficients: WorkloadCoefficients
  teacher: TeacherWorkload
  byMajor: MajorWorkload[]
}
