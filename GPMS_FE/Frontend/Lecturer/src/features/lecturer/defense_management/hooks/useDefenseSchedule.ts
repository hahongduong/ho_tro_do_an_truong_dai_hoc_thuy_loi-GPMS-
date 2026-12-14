import {
  skipToken,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from '@tanstack/react-query'
import { toast } from '@/shared/components/feedback/toast.store'
import { isApiError } from '@/shared/types'
import { defenseScheduleService } from '../services/defenseSchedule.service'
import { defenseEvaluationKeys } from './useDefenseEvaluation'
import {
  DEFENSE_SCHEDULE_ERROR_MAP,
  type AutoDefenseSessionsRequest,
  type UpdateDefenseSessionRequest,
  type ScheduleDefenseSlotRequest,
} from '../types'

export const defenseScheduleKeys = {
  all: ['lecturer', 'defense-schedule'] as const,
  council: (councilPublicId: string) =>
    [...defenseScheduleKeys.all, 'council', councilPublicId] as const,
}

// Ca bảo vệ / xếp ca thay đổi: làm mới cả Lịch bảo vệ lẫn màn Chấm điểm (danh sách ca + sinh viên chưa xếp ca)
function invalidateCouncilSchedule(queryClient: QueryClient, councilPublicId: string) {
  return Promise.all([
    queryClient.invalidateQueries({ queryKey: defenseScheduleKeys.council(councilPublicId) }),
    queryClient.invalidateQueries({ queryKey: defenseEvaluationKeys.gradingBoard(councilPublicId) }),
  ])
}

export function getDefenseScheduleErrorMessage(error: unknown): string {
  if (isApiError(error)) {
    if (typeof error.code === 'number' && DEFENSE_SCHEDULE_ERROR_MAP[error.code]) {
      return DEFENSE_SCHEDULE_ERROR_MAP[error.code]
    }
    return error.message
  }
  if (error instanceof Error) {
    return error.message
  }
  return 'Có lỗi xảy ra khi thao tác với lịch bảo vệ'
}

// 1. Hook lấy dữ liệu Lịch bảo vệ Hội đồng
export function useCouncilDefenseSchedule(councilPublicId?: string) {
  return useQuery({
    queryKey: councilPublicId
      ? defenseScheduleKeys.council(councilPublicId)
      : defenseScheduleKeys.all,
    queryFn: councilPublicId
      ? () => defenseScheduleService.getCouncilDefenseSchedule(councilPublicId)
      : skipToken,
    enabled: Boolean(councilPublicId),
  })
}

// 2. Hook xếp / sửa ca bảo vệ cho 1 sinh viên (thường dùng trong Dialog)
export function useScheduleDefenseSlot(councilPublicId: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({
      defenseAssignmentPublicId,
      data,
    }: {
      defenseAssignmentPublicId: string
      data: ScheduleDefenseSlotRequest
    }) =>
      defenseScheduleService.scheduleDefenseSlot(
        defenseAssignmentPublicId,
        data,
        { skipErrorToast: true },
      ),
    onSuccess: () => {
      toast.success('Xếp ca bảo vệ thành công')
      // Trả promise: ô chọn ca chỉ mở lại khi đã có dữ liệu mới (số thứ tự vừa cấp)
      return invalidateCouncilSchedule(queryClient, councilPublicId)
    },
    onError: (error) => {
      toast.error(getDefenseScheduleErrorMessage(error))
      // Dữ liệu đang hiện có thể đã cũ (trùng số thứ tự do người khác vừa xếp)
      return invalidateCouncilSchedule(queryClient, councilPublicId)
    },
  })
}

// 3. Hook gỡ ca bảo vệ
export function useUnscheduleDefenseSlot(councilPublicId: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (defenseAssignmentPublicId: string) =>
      defenseScheduleService.unscheduleDefenseSlot(defenseAssignmentPublicId, {
        skipErrorToast: true,
      }),
    onSuccess: () => {
      toast.success('Gỡ ca bảo vệ thành công')
      void invalidateCouncilSchedule(queryClient, councilPublicId)
    },
    onError: (error) => {
      toast.error(getDefenseScheduleErrorMessage(error))
    },
  })
}

// Hook tạo nhiều ca và xếp sinh viên trong 1 lần; lỗi hiển thị ngay trong hộp thoại
export function useAutoCreateDefenseSessions(councilPublicId: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (data: AutoDefenseSessionsRequest) =>
      defenseScheduleService.autoCreateSessions(councilPublicId, data),
    onSuccess: (message) => {
      toast.success(message ?? 'Đã tạo ca và chia sinh viên')
      void invalidateCouncilSchedule(queryClient, councilPublicId)
    },
  })
}

// Hook sửa tên, ngày giờ ca (giờ của sinh viên trong ca đổi theo); lỗi hiển thị ngay trong hộp thoại
export function useUpdateDefenseSession(councilPublicId: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({ sessionPublicId, data }: { sessionPublicId: string; data: UpdateDefenseSessionRequest }) =>
      defenseScheduleService.updateDefenseSession(councilPublicId, sessionPublicId, data),
    onSuccess: () => {
      toast.success('Cập nhật ca bảo vệ thành công')
      void invalidateCouncilSchedule(queryClient, councilPublicId)
    },
    // Lỗi (ví dụ ca vừa bị người khác sửa): tải lại để mở lại hộp thấy thông tin mới
    onError: () => {
      void invalidateCouncilSchedule(queryClient, councilPublicId)
    },
  })
}

// 7. Hook xóa ca bảo vệ (sinh viên trong ca về Chưa xếp ca)
export function useDeleteDefenseSession(councilPublicId: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (sessionPublicId: string) =>
      defenseScheduleService.deleteDefenseSession(sessionPublicId),
    onSuccess: () => {
      toast.success('Xóa ca bảo vệ thành công')
      void invalidateCouncilSchedule(queryClient, councilPublicId)
    },
    onError: (error) => {
      toast.error(getDefenseScheduleErrorMessage(error))
    },
  })
}
