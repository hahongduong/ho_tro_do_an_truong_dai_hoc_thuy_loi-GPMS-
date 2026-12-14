import { useEffect, useMemo } from 'react'
import {
  skipToken,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import { createStompClient } from '@/shared/api'
import { toast } from '@/shared/components/feedback/toast.store'
import { defenseEvaluationService } from '../services/defenseEvaluation.service'
import { mergeRealtimeBoard } from '../utils/scoreBoardMerge'
import type {
  CouncilEvaluationRequest,
  CouncilScoreSummaryItem,
  DefenseMinutesRequest,
  DefenseRevisionReviewRequest,
  DefenseScoreBoard,
  DefenseScoreGroup,
  DefenseScoreTrialRequest,
} from '../types'

export const defenseEvaluationKeys = {
  all: ['lecturer', 'defense-evaluation'] as const,
  gradingBoard: (councilPublicId: string) =>
    [...defenseEvaluationKeys.all, 'grading-board', councilPublicId] as const,
  evaluation: (defenseAssignmentPublicId: string) =>
    [...defenseEvaluationKeys.all, 'evaluation', defenseAssignmentPublicId] as const,
  scoreBoard: (defenseAssignmentPublicId: string) =>
    [...defenseEvaluationKeys.all, 'score-board', defenseAssignmentPublicId] as const,
  councilScores: (councilPublicId: string) =>
    [...defenseEvaluationKeys.all, 'council-scores', councilPublicId] as const,
  minutes: (defenseAssignmentPublicId: string) =>
    [...defenseEvaluationKeys.all, 'minutes', defenseAssignmentPublicId] as const,
  revision: (revisionPublicId: string) =>
    [...defenseEvaluationKeys.all, 'revision', revisionPublicId] as const,
}

// ===================== Query =====================

export function useCouncilGradingBoard(councilPublicId?: string) {
  return useQuery({
    queryKey: defenseEvaluationKeys.gradingBoard(councilPublicId ?? ''),
    queryFn: councilPublicId
      ? () => defenseEvaluationService.getGradingBoard(councilPublicId)
      : skipToken,
  })
}

export function useCouncilEvaluation(defenseAssignmentPublicId?: string) {
  return useQuery({
    queryKey: defenseEvaluationKeys.evaluation(defenseAssignmentPublicId ?? ''),
    queryFn: defenseAssignmentPublicId
      ? () => defenseEvaluationService.getCouncilEvaluation(defenseAssignmentPublicId)
      : skipToken,
  })
}

export function useDefenseScoreBoard(defenseAssignmentPublicId?: string) {
  return useQuery({
    queryKey: defenseEvaluationKeys.scoreBoard(defenseAssignmentPublicId ?? ''),
    queryFn: defenseAssignmentPublicId
      ? () => defenseEvaluationService.getScoreBoard(defenseAssignmentPublicId)
      : skipToken,
  })
}

export function useCouncilScoreSummary(councilPublicId?: string) {
  return useQuery({
    queryKey: defenseEvaluationKeys.councilScores(councilPublicId ?? ''),
    queryFn: councilPublicId
      ? () => defenseEvaluationService.getCouncilScoreBoards(councilPublicId)
      : skipToken,
  })
}

export function useDefenseMinutes(defenseAssignmentPublicId?: string) {
  return useQuery({
    queryKey: defenseEvaluationKeys.minutes(defenseAssignmentPublicId ?? ''),
    queryFn: defenseAssignmentPublicId
      ? () => defenseEvaluationService.getMinutes(defenseAssignmentPublicId)
      : skipToken,
  })
}

export function useDefenseRevisionDetail(revisionPublicId?: string | null) {
  return useQuery({
    queryKey: defenseEvaluationKeys.revision(revisionPublicId ?? ''),
    queryFn: revisionPublicId
      ? () => defenseEvaluationService.getRevision(revisionPublicId)
      : skipToken,
  })
}

// ===================== Mutation =====================

// Sau mỗi thao tác Bước 14: làm mới toàn bộ dữ liệu Hội đồng liên quan
function useInvalidateDefenseEvaluation() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: defenseEvaluationKeys.all })
}

export function useSaveCouncilEvaluation(defenseAssignmentPublicId: string) {
  const invalidate = useInvalidateDefenseEvaluation()
  return useMutation({
    mutationFn: (data: CouncilEvaluationRequest) =>
      defenseEvaluationService.saveCouncilEvaluation(defenseAssignmentPublicId, data),
    onSuccess: (_, data) => {
      toast.success(
        data.submit
          ? 'Đã lưu & gửi điểm chính thức thành công'
          : 'Đã lưu nháp phiếu chấm điểm',
      )
      void invalidate()
    },
  })
}

export function useSaveDefenseMinutes(defenseAssignmentPublicId: string) {
  const invalidate = useInvalidateDefenseEvaluation()
  return useMutation({
    mutationFn: (data: DefenseMinutesRequest) =>
      defenseEvaluationService.saveMinutes(defenseAssignmentPublicId, data),
    onSuccess: () => void invalidate(),
  })
}

export function useFinalizeDefenseMinutes(defenseAssignmentPublicId: string) {
  const invalidate = useInvalidateDefenseEvaluation()
  return useMutation({
    mutationFn: () => defenseEvaluationService.finalizeMinutes(defenseAssignmentPublicId),
    onSuccess: () => void invalidate(),
  })
}

export function useReopenDefenseMinutes(defenseAssignmentPublicId: string) {
  const invalidate = useInvalidateDefenseEvaluation()
  return useMutation({
    mutationFn: () => defenseEvaluationService.reopenMinutes(defenseAssignmentPublicId),
    onSuccess: () => void invalidate(),
  })
}

// Chủ tịch / Thư ký chốt ca: phiếu chấm Hội đồng của sinh viên trong ca bị khóa
export function useFinalizeDefenseSession() {
  const invalidate = useInvalidateDefenseEvaluation()
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (sessionPublicId: string) => defenseEvaluationService.finalizeSession(sessionPublicId),
    onSuccess: () => {
      toast.success('Đã chốt ca bảo vệ')
      void invalidate()
      // Lịch bảo vệ cũng hiển thị trạng thái chốt của ca
      void queryClient.invalidateQueries({ queryKey: ['lecturer', 'defense-schedule'] })
    },
  })
}

export function useCompleteDefense() {
  const invalidate = useInvalidateDefenseEvaluation()
  return useMutation({
    mutationFn: ({
      defenseAssignmentPublicId,
      confirmAbsent,
    }: {
      defenseAssignmentPublicId: string
      confirmAbsent: boolean
    }) => defenseEvaluationService.completeDefense(defenseAssignmentPublicId, confirmAbsent),
    onSuccess: () => void invalidate(),
  })
}

export function useReviewDefenseRevision() {
  const invalidate = useInvalidateDefenseEvaluation()
  return useMutation({
    mutationFn: ({
      revisionPublicId,
      data,
    }: {
      revisionPublicId: string
      data: DefenseRevisionReviewRequest
    }) => defenseEvaluationService.reviewRevision(revisionPublicId, data),
    onSuccess: (_, { data }) => {
      toast.success(
        data.decision === 'APPROVED'
          ? 'Đã duyệt bản sửa báo cáo sau bảo vệ'
          : 'Đã trả lại bản sửa báo cáo cho sinh viên',
      )
      void invalidate()
    },
  })
}

// ===================== Realtime (WebSocket STOMP) =====================

/**
 * Nghe bảng điểm bảo vệ realtime của các sinh viên và cập nhật thẳng vào cache TanStack.
 * - fullView = true (Chủ tịch / Thư ký): chỉ nghe kênh riêng /user/queue/defense-score/{id} (bản đầy đủ).
 * - fullView = false (Ủy viên): nghe topic chung /topic/defense-score/{id} (đã ẩn điểm khi chưa đủ 5/5).
 * Bản tin có version nhỏ hơn bản đang giữ thì bỏ qua. Kết nối (lại) thành công → tải lại bằng REST.
 */
export function useDefenseScoreRealtime(
  defenseAssignmentPublicIds: string[],
  fullView: boolean,
  councilPublicId?: string,
) {
  const queryClient = useQueryClient()
  // Khóa ổn định để không kết nối lại khi mảng id chỉ đổi tham chiếu
  const idsKey = useMemo(
    () => [...defenseAssignmentPublicIds].sort().join(','),
    [defenseAssignmentPublicIds],
  )

  useEffect(() => {
    const ids = idsKey ? idsKey.split(',') : []
    if (ids.length === 0) return

    // Mỗi cache được ghép với chính dữ liệu nó đang giữ: bảng tổng hợp vẫn giữ được phiếu của mình
    // kể cả khi chưa mở bảng điểm chi tiết của sinh viên đó
    const applyBoard = (incoming: DefenseScoreBoard) => {
      const key = defenseEvaluationKeys.scoreBoard(incoming.defenseAssignmentPublicId)
      const current = queryClient.getQueryData<DefenseScoreBoard>(key)
      if (!current || incoming.version >= current.version) {
        const { board, ownScoreKept } = mergeRealtimeBoard(incoming, current)
        queryClient.setQueryData(key, board)
        // Điểm của mình đang lấy từ dữ liệu cũ (có thể vừa sửa ở máy khác) → tải lại cho chắc
        if (ownScoreKept) void queryClient.invalidateQueries({ queryKey: key })
      }
      if (councilPublicId) {
        let summaryKeptOwnScore = false
        const summaryKey = defenseEvaluationKeys.councilScores(councilPublicId)
        queryClient.setQueryData<CouncilScoreSummaryItem[]>(summaryKey, (items) =>
          items?.map((item) => {
            if (
              item.defenseAssignmentPublicId !== incoming.defenseAssignmentPublicId ||
              incoming.version < item.board.version
            ) {
              return item
            }
            const { board, ownScoreKept } = mergeRealtimeBoard(incoming, item.board)
            summaryKeptOwnScore ||= ownScoreKept
            return { ...item, board }
          }),
        )
        if (summaryKeptOwnScore) void queryClient.invalidateQueries({ queryKey: summaryKey })
      }
    }

    const client = createStompClient()
    client.onConnect = () => {
      ids.forEach((id) => {
        const destination = fullView
          ? `/user/queue/defense-score/${id}`
          : `/topic/defense-score/${id}`
        client.subscribe(destination, (message) => {
          try {
            applyBoard(JSON.parse(message.body) as DefenseScoreBoard)
          } catch {
            // Bản tin hỏng thì bỏ qua, lần tải lại kế tiếp sẽ đồng bộ
          }
        })
      })
      // Kết nối (lại) xong: tải lại snapshot bảng điểm để không lỡ cập nhật trong lúc mất kết nối
      void queryClient.invalidateQueries({
        queryKey: [...defenseEvaluationKeys.all, 'score-board'],
      })
      if (councilPublicId) {
        void queryClient.invalidateQueries({
          queryKey: defenseEvaluationKeys.councilScores(councilPublicId),
        })
      }
    }
    client.activate()
    return () => {
      void client.deactivate()
    }
  }, [idsKey, fullView, councilPublicId, queryClient])
}

/** Bảng thử điểm của Chủ tịch / Thư ký: chỉ tính, không lưu, không làm mới dữ liệu khác */
export function useDefenseScoreTrial(defenseAssignmentPublicId: string) {
  return useMutation({
    mutationFn: (data: DefenseScoreTrialRequest) =>
      defenseEvaluationService.trialScore(defenseAssignmentPublicId, data),
  })
}

/**
 * Phiếu của 1 người chấm cho popup xem thử; không giữ cache để mỗi lần mở lấy dữ liệu mới.
 * boardVersion nằm trong key: bảng điểm trực tiếp đổi (người chấm nộp lại) thì tải lại phiếu ngay.
 */
export function useDefenseGraderSheet(
  target: {
    defenseAssignmentPublicId: string
    group: DefenseScoreGroup
    graderPublicId: string
  },
  boardVersion: number,
) {
  const { defenseAssignmentPublicId, group, graderPublicId } = target
  return useQuery({
    queryKey: [
      'lecturer', 'defense-grader-sheet', defenseAssignmentPublicId, group, graderPublicId, boardVersion,
    ],
    queryFn: () =>
      defenseEvaluationService.getGraderSheet(defenseAssignmentPublicId, group, graderPublicId),
    // Giữ phiếu đang xem trong lúc tải phiên bản mới
    placeholderData: (previous) => previous,
    gcTime: 0,
  })
}

/** Tính thử theo bộ điểm đang nhập (API chỉ tính, không lưu); requestKey là JSON của bộ điểm, '' = chưa tính */
export function useDefenseScoreTrialPreview(defenseAssignmentPublicId: string, requestKey: string) {
  return useQuery({
    queryKey: ['lecturer', 'defense-score-trial', defenseAssignmentPublicId, requestKey],
    queryFn: () =>
      defenseEvaluationService.trialScore(
        defenseAssignmentPublicId,
        JSON.parse(requestKey) as DefenseScoreTrialRequest,
      ),
    enabled: requestKey !== '',
    gcTime: 0,
  })
}
