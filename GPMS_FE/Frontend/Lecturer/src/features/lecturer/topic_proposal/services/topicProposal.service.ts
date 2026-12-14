import { apiClient } from '@/shared/api'
import { API_ENDPOINTS } from '@/shared/api/endpoints'
import type { ApiResponse } from '@/shared/types'
import { formatDate } from '@/shared/utils'
import type {
  DeadlineMilestone,
  RawDeadlinesGroupedResponse,
  TopicDeadlineInfo,
  TopicProposalCounts,
  TopicTitleFilterParams,
  TopicTitleHistoryResponse,
  TopicTitleReviewRequest,
} from '../types/topicProposal.types'

export const OUTLINE_DEADLINE_CODE = 'SV_CHINH_SUA_NOP_LAI_DE_CUONG'

export function computeTopicDeadlineStatus(
  deadline?: DeadlineMilestone | null,
): TopicDeadlineInfo {
  if (!deadline || !deadline.startDate) {
    return {
      status: 'NOT_CONFIGURED',
      label: 'Chưa có',
      canTeacherReview: false,
      startDate: null,
      endDate: null,
    }
  }

  const now = new Date()
  const start = new Date(deadline.startDate)
  // Chưa đặt giờ kết thúc: mở từ giờ bắt đầu, chưa có hạn cuối
  const end = deadline.endDate ? new Date(deadline.endDate) : null
  const endText = deadline.endDate ? formatDate(deadline.endDate, 'full') : 'chưa có hạn cuối'

  if (deadline.status === 'EXTENDED') {
    return {
      status: 'EXTENDED',
      label: `Đã hết hạn nộp — Đang gia hạn chấm đến ${endText}`,
      canTeacherReview: true,
      startDate: deadline.startDate,
      endDate: deadline.endDate ?? null,
    }
  }

  if (deadline.status === 'COMPLETED' || (end && now > end)) {
    return {
      status: 'CLOSED',
      label: `Đã hết hạn (${endText})`,
      canTeacherReview: false,
      startDate: deadline.startDate,
      endDate: deadline.endDate ?? null,
    }
  }

  if (now < start) {
    return {
      status: 'NOT_STARTED',
      label: `Chưa mở (Từ ${formatDate(deadline.startDate, 'full')})`,
      canTeacherReview: false,
      startDate: deadline.startDate,
      endDate: deadline.endDate ?? null,
    }
  }

  return {
    status: 'OPEN',
    label: `Từ ${formatDate(deadline.startDate, 'full')} đến ${endText}`,
    canTeacherReview: true,
    startDate: deadline.startDate,
    endDate: deadline.endDate ?? null,
  }
}

export const topicProposalService = {
  /** 1. Lấy danh sách yêu cầu tên đề tài của sinh viên hướng dẫn */
  getRequestsForSupervisor: async (
    params?: TopicTitleFilterParams,
  ): Promise<TopicTitleHistoryResponse[]> => {
    const cleanParams: Record<string, string> = {}
    if (params?.semesterId) cleanParams.semesterId = params.semesterId
    if (params?.status) cleanParams.status = params.status

    const response = await apiClient.get<ApiResponse<TopicTitleHistoryResponse[]>>(
      API_ENDPOINTS.topicTitle.supervisorRequests,
      { params: cleanParams },
    )
    return response.data.data ?? []
  },

  /** 2. GVHD chính duyệt hoặc từ chối yêu cầu */
  reviewTopicTitle: async (
    publicId: string,
    payload: TopicTitleReviewRequest,
  ): Promise<void> => {
    await apiClient.put<ApiResponse<null>>(
      API_ENDPOINTS.topicTitle.review(publicId),
      payload,
    )
  },

  /** 3. Xem toàn bộ lịch sử thay đổi tên của 1 đề tài cụ thể */
  getTopicHistory: async (
    topicPublicId: string,
  ): Promise<TopicTitleHistoryResponse[]> => {
    const response = await apiClient.get<ApiResponse<TopicTitleHistoryResponse[]>>(
      API_ENDPOINTS.topicTitle.historyByTopic(topicPublicId),
    )
    return response.data.data ?? []
  },

  /** 4. Lấy mốc thời hạn nộp đề cương / đổi tên đề tài theo học kỳ */
  getOutlineDeadline: async (
    semesterId: string,
  ): Promise<DeadlineMilestone | null> => {
    const response = await apiClient.get<
      ApiResponse<RawDeadlinesGroupedResponse | DeadlineMilestone[]>
    >(API_ENDPOINTS.topicTitle.deadlines, {
      params: { semesterId },
      skipErrorToast: true,
    })
    const grouped = response.data.data
    let milestones: DeadlineMilestone[] = []
    if (Array.isArray(grouped)) {
      milestones = grouped
    } else if (grouped && typeof grouped === 'object') {
      milestones = [
        ...(grouped.giaoNhanDeadlines ?? []),
        ...(grouped.thucHienDeadlines ?? []),
        ...(grouped.danhGiaDeadlines ?? []),
        ...(grouped.stage1 ?? []),
        ...(grouped.stage2 ?? []),
        ...(grouped.stage3 ?? []),
      ]
    }
    return (
      milestones.find(
        (m) =>
          (m.templateCode ?? m.code) === OUTLINE_DEADLINE_CODE,
      ) ??
      milestones.find((m) => (m.templateCode ?? m.code) === 'NOP_DE_CUONG') ??
      milestones.find((m) => (m.templateCode ?? m.code) === 'CHOT_TEN_DE_TAI') ??
      milestones.find((m) => m.name?.toLowerCase().includes('đề cương')) ??
      null
    )
  },

  /** Tính tổng số lượng đơn theo từng trạng thái */
  /**
   * Đếm số đơn theo trạng thái; `unsubmittedCount` = số SV chưa gửi tên đề tài,
   * `allCount` = số SV ở tab Tất cả.
   */
  getCounts: (
    items: TopicTitleHistoryResponse[],
    unsubmittedCount: number,
    allCount: number,
  ): TopicProposalCounts => {
    let pending = 0
    let approved = 0
    let rejected = 0
    for (const item of items) {
      if (item.status === 'PENDING') pending++
      else if (item.status === 'APPROVED') approved++
      else if (item.status === 'REJECTED') rejected++
    }
    return {
      pending,
      approved,
      rejected,
      unsubmitted: unsubmittedCount,
      all: allCount,
    }
  },
}
