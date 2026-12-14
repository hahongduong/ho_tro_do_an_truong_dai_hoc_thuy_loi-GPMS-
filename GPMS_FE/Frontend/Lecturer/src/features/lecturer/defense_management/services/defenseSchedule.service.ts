import { apiClient, API_ENDPOINTS } from '@/shared/api'
import type { ApiResponse } from '@/shared/types'
import type {
  AutoDefenseSessionsRequest,
  CouncilDefenseSchedule,
  ScheduleDefenseSlotRequest,
  UpdateDefenseSessionRequest,
} from '../types'

export const defenseScheduleService = {
  // 1. GET /defense-council/{councilPublicId}/defense-schedule
  getCouncilDefenseSchedule: async (
    councilPublicId: string,
  ): Promise<CouncilDefenseSchedule> => {
    const res = await apiClient.get<ApiResponse<CouncilDefenseSchedule>>(
      API_ENDPOINTS.defenseSchedule.councilSchedule(councilPublicId),
    )
    return res.data.data
  },

  // 2. PUT /defense-assignment/{defenseAssignmentPublicId}/defense-slot
  scheduleDefenseSlot: async (
    defenseAssignmentPublicId: string,
    data: ScheduleDefenseSlotRequest,
    options?: { skipErrorToast?: boolean },
  ): Promise<void> => {
    const res = await apiClient.put<ApiResponse<void>>(
      API_ENDPOINTS.defenseSchedule.scheduleSlot(defenseAssignmentPublicId),
      data,
      {
        skipErrorToast: options?.skipErrorToast,
      },
    )
    return res.data.data
  },

  // 3. DELETE /defense-assignment/{defenseAssignmentPublicId}/defense-slot
  unscheduleDefenseSlot: async (
    defenseAssignmentPublicId: string,
    options?: { skipErrorToast?: boolean },
  ): Promise<void> => {
    const res = await apiClient.delete<ApiResponse<void>>(
      API_ENDPOINTS.defenseSchedule.unscheduleSlot(defenseAssignmentPublicId),
      {
        skipErrorToast: options?.skipErrorToast,
      },
    )
    return res.data.data
  },

  // PUT /defense-council/{councilPublicId}/defense-session/{sessionPublicId}
  updateDefenseSession: async (
    councilPublicId: string,
    sessionPublicId: string,
    data: UpdateDefenseSessionRequest,
  ): Promise<void> => {
    const res = await apiClient.put<ApiResponse<void>>(
      API_ENDPOINTS.defenseSchedule.updateSession(councilPublicId, sessionPublicId),
      data,
      { skipErrorToast: true },
    )
    return res.data.data
  },

  // POST /defense-council/{councilPublicId}/defense-session/auto – tất cả hoặc không; trả message của BE
  autoCreateSessions: async (
    councilPublicId: string,
    data: AutoDefenseSessionsRequest,
  ): Promise<string | undefined> => {
    const res = await apiClient.post<ApiResponse<void>>(
      API_ENDPOINTS.defenseSchedule.autoSessions(councilPublicId),
      data,
      { skipErrorToast: true },
    )
    return res.data.message
  },

  // 5. DELETE /defense-session/{sessionPublicId}
  deleteDefenseSession: async (sessionPublicId: string): Promise<void> => {
    const res = await apiClient.delete<ApiResponse<void>>(
      API_ENDPOINTS.defenseSchedule.deleteSession(sessionPublicId),
      { skipErrorToast: true },
    )
    return res.data.data
  },
}
