import type { TeacherWorkload, WorkloadAmount, WorkloadCoefficients } from '@/features/lecturer'

export interface WorkloadMajorOption {
  publicId: string
  code?: string | null
  name: string
}

/** GET /statistic/workload */
export interface DepartmentWorkloadResponse {
  semesterPublicId: string
  semesterName: string
  /** Tên khoa của Trưởng bộ môn, hoặc "Tất cả ngành" với Admin */
  scopeName: string
  /** Ngành sinh viên đang lọc; null = cả khoa */
  selectedMajorPublicId?: string | null
  majors: WorkloadMajorOption[]
  coefficients: WorkloadCoefficients
  teachers: TeacherWorkload[]
  total: WorkloadAmount
}

export interface DepartmentWorkloadParams {
  semesterId: string
  /** '' = cả khoa */
  majorId?: string
}
