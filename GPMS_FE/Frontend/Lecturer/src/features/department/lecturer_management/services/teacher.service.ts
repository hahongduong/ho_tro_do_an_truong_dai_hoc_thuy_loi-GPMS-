import { apiClient, API_ENDPOINTS } from '@/shared/api'
import type { ApiResponse, SpringPage } from '@/shared/types'
import {
  compactParams,
  getFilenameFromDisposition,
  toSpringPage,
  type DownloadedFile,
  type RawSpringPage,
} from '@/shared/utils'
import type { MajorOption } from '@/features/department/student_management'
import type {
  AcademicTitle,
  AdvisorImportResponse,
  AssignAdvisorsRequest,
  TeacherCreationRequest,
  TeacherUpdateRequest,
  TeacherDetail,
  TeacherImportResponse,
  TeacherListItem,
  TeacherListParams,
  TeacherAllListParams,
  TeacherWriteResult,
} from '../types'

const TEACHER = API_ENDPOINTS.departmentTeacher

// BE đọc file Excel tối đa 50MB, có thể lâu hơn timeout mặc định 30 giây của apiClient
const IMPORT_TIMEOUT_MS = 5 * 60 * 1000
// Sinh file Excel toàn bộ giảng viên có thể lâu hơn timeout mặc định
const EXPORT_TIMEOUT_MS = 2 * 60 * 1000

// 4 bản ghi học hàm, học vị được backend gieo mầm mặc định trong ApplicationInitConfig
export const DEFAULT_ACADEMIC_TITLES: AcademicTitle[] = [
  { id: 1, code: 'MASTER', name: 'Thạc sĩ', abbreviation: 'ThS.', sortOrder: 1 },
  { id: 2, code: 'DOCTOR', name: 'Tiến sĩ', abbreviation: 'TS.', sortOrder: 2 },
  { id: 3, code: 'ASSOCIATE_PROFESSOR', name: 'Phó Giáo sư', abbreviation: 'PGS.TS.', sortOrder: 3 },
  { id: 4, code: 'PROFESSOR', name: 'Giáo sư', abbreviation: 'GS.TS.', sortOrder: 4 },
]

// Bỏ các bộ lọc rỗng / "tất cả" trước khi gửi lên /teacher/all và /teacher/export
function toAllListQuery(params: TeacherAllListParams): Record<string, string | boolean> {
  const cleanParams: Record<string, string | boolean> = {}
  if (params.semesterId && params.semesterId !== 'all') {
    cleanParams.semesterId = params.semesterId
  }
  if (params.keyword?.trim()) {
    cleanParams.keyword = params.keyword.trim()
  } else if (params.name?.trim()) {
    cleanParams.keyword = params.name.trim()
  }
  if (params.majorId?.trim()) {
    cleanParams.majorId = params.majorId.trim()
  }
  if (params.unitType && params.unitType !== 'ALL' && (params.unitType as string) !== '') {
    cleanParams.unitType = params.unitType
  }
  if (params.isAssigned !== undefined) {
    cleanParams.isAssigned = params.isAssigned
  }
  return cleanParams
}

// Giống một @Service: chỉ gọi API và bóc wrapper ApiResponse, không xử lý giao diện
export const teacherService = {
  // GET /teacher/all?semesterId=...&keyword=...&majorId=...&unitType=...&isAssigned=...
  // Lấy toàn bộ danh sách giáo viên hệ thống không phân trang từ backend
  async getAllTeachersList(
    params: TeacherAllListParams,
    config?: { skipErrorToast?: boolean },
  ): Promise<TeacherListItem[]> {
    const res = await apiClient.get<ApiResponse<TeacherListItem[]>>(TEACHER.all, {
      params: toAllListQuery(params),
      skipErrorToast: config?.skipErrorToast,
    })
    return res.data?.data || []
  },

  // GET /teacher/export (cùng tham số với /teacher/all): file Excel danh sách giảng viên theo bộ lọc
  async exportTeachers(params: TeacherAllListParams): Promise<DownloadedFile> {
    const res = await apiClient.get<Blob>(TEACHER.export, {
      params: toAllListQuery(params),
      responseType: 'blob',
      timeout: EXPORT_TIMEOUT_MS,
    })
    const filename = getFilenameFromDisposition(
      res.headers?.['content-disposition'],
      'danh_sach_giang_vien.xlsx',
    )
    const blob = new Blob([res.data], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    })
    return { blob, filename }
  },

  // GET /teacher?keyword=...&majorId=...&unitType=...&isAssigned=...&page=0&size=15&sort=name,asc
  // Không gửi sort thì BE tự sắp: đang hoạt động trước, mới thêm trước
  async getTeachers(
    params: TeacherListParams,
    config?: { skipErrorToast?: boolean },
  ): Promise<SpringPage<TeacherListItem>> {
    const cleanParams = { ...params }
    if (cleanParams.unitType === 'ALL' || cleanParams.unitType === '') {
      delete cleanParams.unitType
    }
    if (cleanParams.semesterId === 'all' || cleanParams.semesterId === '') {
      delete cleanParams.semesterId
    }
    const res = await apiClient.get<ApiResponse<RawSpringPage<TeacherListItem>>>(TEACHER.base, {
      params: compactParams(cleanParams),
      // sort dạng mảng → ?sort=a,asc&sort=b,desc (đúng kiểu Spring Pageable), không phải sort[]=...
      paramsSerializer: { indexes: null },
      skipErrorToast: config?.skipErrorToast,
    })
    // BE có thể trả Page phẳng hoặc PagedModel ({ content, page: {...} }) → đưa về một dạng
    return toSpringPage(res.data.data, params)
  },

  // POST /semesters/{semesterId}/advisors — Cấu hình danh sách giáo viên hướng dẫn trong kỳ.
  // Body khớp AssignAdvisorsRequest: { teacherIds: Long[], maxStudentsPerTeacher? }
  async assignAdvisors(semesterId: string, body: AssignAdvisorsRequest): Promise<string> {
    const payload: AssignAdvisorsRequest = { teacherIds: body.teacherIds }
    if (body.maxStudentsPerTeacher !== undefined) {
      payload.maxStudentsPerTeacher = body.maxStudentsPerTeacher
    }
    const res = await apiClient.post<ApiResponse<null>>(TEACHER.advisors(semesterId), payload)
    return res.data.message || 'Cấu hình danh sách giáo viên hướng dẫn thành công'
  },

  // GET /teacher/{publicId} — publicId sai định dạng UUID hoặc không có → 404, code 3009 (Giáo viên không tồn tại)
  async getTeacherDetail(publicId: string): Promise<TeacherDetail> {
    const res = await apiClient.get<ApiResponse<TeacherDetail>>(TEACHER.detail(publicId))
    return res.data.data
  },

  // POST /teacher/import — multipart, part tên "file" (giống @RequestParam("file") MultipartFile)
  async importTeachers(file: File): Promise<TeacherImportResponse> {
    const formData = new FormData()
    formData.append('file', file)
    const res = await apiClient.post<ApiResponse<TeacherImportResponse>>(TEACHER.import, formData, {
      // Ghi đè header JSON mặc định của apiClient (nếu không, axios đổi FormData thành JSON → BE trả 1006).
      // Trên trình duyệt axios tự bỏ header này để trình duyệt đặt multipart kèm boundary
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: IMPORT_TIMEOUT_MS,
      // Lỗi mức toàn file (4000, 2007) hiện ngay dưới ô chọn file, không toast
      skipErrorToast: true,
    })
    return res.data.data
  },

  // POST /teacher — thêm thủ công 1 giáo viên. Response chỉ có code + message
  async createTeacher(body: TeacherCreationRequest): Promise<TeacherWriteResult> {
    const res = await apiClient.post<ApiResponse<unknown>>(TEACHER.base, body, {
      // Lỗi (4000, 3006, 3007...) hiện ngay trong form. Cảnh báo 1100 vẫn để interceptor hiện toast vàng
      skipErrorToast: true,
    })
    return { code: res.data.code, message: res.data.message }
  },

  // GET /teacher/academic-titles — Danh mục học hàm, học vị
  async getAcademicTitles(): Promise<AcademicTitle[]> {
    try {
      const res = await apiClient.get<ApiResponse<AcademicTitle[]>>(TEACHER.academicTitles, {
        skipErrorToast: true,
      })
      const data = res.data?.data
      if (Array.isArray(data) && data.length > 0) {
        return data
      }
    } catch {
      // Bỏ qua lỗi mạng, dùng danh mục mặc định
    }
    return DEFAULT_ACADEMIC_TITLES
  },

  // GET /teacher/available?semesterId=&keyword= — Danh sách giảng viên khả dụng chưa làm GVHD trong kỳ.
  // BE trả List<TeacherResponse> (không phân trang)
  async getAvailableTeachers(params: {
    semesterId?: string
    keyword?: string
  }): Promise<TeacherListItem[]> {
    const res = await apiClient.get<ApiResponse<TeacherListItem[]>>(TEACHER.available, {
      params: compactParams(params),
    })
    return res.data.data ?? []
  },

  // POST /semesters/{semesterId}/advisors/import-excel — Import file Excel danh sách GVHD trong kỳ
  async importAdvisorsExcel(semesterId: string, file: File): Promise<AdvisorImportResponse> {
    const formData = new FormData()
    formData.append('file', file)
    const res = await apiClient.post<ApiResponse<AdvisorImportResponse>>(
      TEACHER.importAdvisorsExcel(semesterId),
      formData,
      {
        headers: { 'Content-Type': 'multipart/form-data' },
        timeout: IMPORT_TIMEOUT_MS,
      },
    )
    return res.data?.data || {
      totalRows: 0,
      successCount: 0,
      skippedCount: 0,
      failedCount: 0,
      errors: [],
    }
  },

  // GET /teacher/managed-major — Lấy ngành mà TBM phụ trách quản lý
  async getManagedMajor(): Promise<MajorOption | null> {
    const res = await apiClient.get<ApiResponse<MajorOption | null>>('/teacher/managed-major')
    // BE bỏ hẳn field data khi null (NON_NULL) → đổi về null, vì React Query coi undefined là lỗi
    return res.data.data ?? null
  },

  // PUT /teacher/{id} — cập nhật thông tin giảng viên
  async updateTeacher(id: string | number, body: TeacherUpdateRequest): Promise<TeacherWriteResult> {
    const res = await apiClient.put<ApiResponse<unknown>>(TEACHER.detail(String(id)), body, {
      skipErrorToast: true,
    })
    return { code: res.data.code, message: res.data.message }
  },

  // DELETE /teacher/{id} — xóa giảng viên
  async deleteTeacher(id: string | number): Promise<string> {
    const res = await apiClient.delete<ApiResponse<unknown>>(TEACHER.detail(String(id)))
    return res.data.message || 'Xóa giảng viên thành công'
  },
}
