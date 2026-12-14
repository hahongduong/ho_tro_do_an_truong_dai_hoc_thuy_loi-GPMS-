import { apiClient } from '@/shared/api'
import { API_ENDPOINTS } from '@/shared/api/endpoints'
import type { ApiResponse } from '@/shared/types'
import type { MyWorkloadResponse } from '../types'

export const workloadStatisticService = {
  /** GET /statistic/workload/me?semesterId= */
  async getMyWorkload(semesterId: string): Promise<MyWorkloadResponse> {
    const res = await apiClient.get<ApiResponse<MyWorkloadResponse>>(
      API_ENDPOINTS.workloadStatistic.me,
      { params: { semesterId } },
    )
    return res.data.data
  },
}
