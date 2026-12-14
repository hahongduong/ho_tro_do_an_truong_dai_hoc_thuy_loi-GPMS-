import { apiClient } from '@/shared/api'
import { API_ENDPOINTS } from '@/shared/api/endpoints'
import type { ApiResponse } from '@/shared/types'
import { getFilenameFromDisposition, type DownloadedFile } from '@/shared/utils/download'
import type { DepartmentWorkloadParams, DepartmentWorkloadResponse } from '../types'

const EXPORT_FALLBACK_FILENAME = 'thong_ke_gio_do_an.xlsx'
const EXPORT_TIMEOUT_MS = 60_000

const toParams = ({ semesterId, majorId }: DepartmentWorkloadParams) =>
  majorId ? { semesterId, majorId } : { semesterId }

export const departmentWorkloadService = {
  /** GET /statistic/workload?semesterId=&majorId= */
  async getWorkload(params: DepartmentWorkloadParams): Promise<DepartmentWorkloadResponse> {
    const res = await apiClient.get<ApiResponse<DepartmentWorkloadResponse>>(
      API_ENDPOINTS.workloadStatistic.base,
      { params: toParams(params) },
    )
    return res.data.data
  },

  /** GET /statistic/workload/export: file Excel (Cả khoa + mỗi ngành một sheet, hoặc chỉ ngành đang chọn) */
  async exportWorkload(params: DepartmentWorkloadParams): Promise<DownloadedFile> {
    const res = await apiClient.get<Blob>(API_ENDPOINTS.workloadStatistic.export, {
      params: toParams(params),
      responseType: 'blob',
      timeout: EXPORT_TIMEOUT_MS,
    })
    return {
      blob: res.data,
      filename: getFilenameFromDisposition(
        res.headers['content-disposition'] as string | undefined,
        EXPORT_FALLBACK_FILENAME,
      ),
    }
  },
}
