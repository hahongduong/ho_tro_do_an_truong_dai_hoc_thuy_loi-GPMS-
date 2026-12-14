import { apiClient, API_ENDPOINTS } from '@/shared/api'
import type { ApiResponse } from '@/shared/types'
import type { StudentTimeline } from '../types/timeline.types'

export const timelineService = {
  /** Lộ trình 5 giai đoạn của học kỳ hiện tại */
  async getCurrent(): Promise<StudentTimeline> {
    const res = await apiClient.get<ApiResponse<StudentTimeline>>(API_ENDPOINTS.timeline.student)
    return res.data.data
  },
}
