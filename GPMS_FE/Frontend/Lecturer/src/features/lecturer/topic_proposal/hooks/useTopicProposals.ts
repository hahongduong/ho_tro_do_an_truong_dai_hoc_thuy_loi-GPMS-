import { useMemo, useState } from 'react'
import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import { apiClient, API_ENDPOINTS, referenceDataQueryOptions } from '@/shared/api'
import { toast } from '@/shared/components/feedback/toast.store'
import { semesterService } from '@/shared/services/semester.service'
import type { ApiResponse } from '@/shared/types'
import type { SemesterResponse } from '@/shared/types/semester.types'
import {
  computeTopicDeadlineStatus,
  topicProposalService,
} from '../services/topicProposal.service'
import { useSupervisorOutlineList } from '@/features/lecturer/outline_review'
import {
  isNoRequestRow,
  type TopicProposalNoRequestRow,
  type TopicProposalRow,
} from '../types/topicProposal.types'
import type {
  TopicProposalCounts,
  TopicProposalTabStatus,
  TopicTitleFilterParams,
  TopicTitleHistoryResponse,
  TopicTitleReviewRequest,
} from '../types/topicProposal.types'

const PAGE_SIZE = 15

export const TOPIC_TITLE_QUERY_KEYS = {
  all: ['lecturer', 'topic-proposals'] as const,
  requests: (params?: TopicTitleFilterParams) =>
    [...TOPIC_TITLE_QUERY_KEYS.all, 'requests', params] as const,
  history: (topicPublicId: string) =>
    [...TOPIC_TITLE_QUERY_KEYS.all, 'history', topicPublicId] as const,
  deadline: (semesterId: string | undefined) =>
    [...TOPIC_TITLE_QUERY_KEYS.all, 'deadline', semesterId] as const,
  semesters: ['lecturer', 'topic-proposals', 'semesters'] as const,
  currentSemester: ['lecturer', 'topic-proposals', 'current-semester'] as const,
}

/** Danh sách học kỳ cho dropdown chọn học kỳ */
export function useTopicProposalSemesters() {
  return useQuery({
    queryKey: TOPIC_TITLE_QUERY_KEYS.semesters,
    queryFn: () => semesterService.getAllSemesters(),
    ...referenceDataQueryOptions,
  })
}

/** Học kỳ hiện tại (bỏ qua toast lỗi để có fallback mượt mà) */
export function useTopicProposalCurrentSemester() {
  return useQuery({
    queryKey: TOPIC_TITLE_QUERY_KEYS.currentSemester,
    queryFn: async () => {
      const response = await apiClient.get<ApiResponse<SemesterResponse>>(
        API_ENDPOINTS.semester.current,
        { skipErrorToast: true },
      )
      return response.data.data
    },
    ...referenceDataQueryOptions,
    retry: false,
  })
}

/** Hook lấy deadline mốc nộp đề cương / đổi tên */
export function useTopicTitleDeadline(semesterId?: string) {
  return useQuery({
    queryKey: TOPIC_TITLE_QUERY_KEYS.deadline(semesterId),
    queryFn: () => topicProposalService.getOutlineDeadline(semesterId!),
    enabled: Boolean(semesterId),
  })
}

/** Hook lấy danh sách yêu cầu */
export function useTopicTitleRequests(params?: TopicTitleFilterParams) {
  return useQuery({
    queryKey: TOPIC_TITLE_QUERY_KEYS.requests(params),
    queryFn: () => topicProposalService.getRequestsForSupervisor(params),
    placeholderData: keepPreviousData,
  })
}

/** Hook lấy lịch sử của 1 đề tài */
export function useTopicTitleHistory(topicPublicId?: string) {
  return useQuery({
    queryKey: TOPIC_TITLE_QUERY_KEYS.history(topicPublicId || ''),
    queryFn: () => topicProposalService.getTopicHistory(topicPublicId!),
    enabled: Boolean(topicPublicId),
  })
}

/** Hook duyệt hoặc từ chối yêu cầu */
export function useReviewTopicTitle() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({
      publicId,
      payload,
    }: {
      publicId: string
      payload: TopicTitleReviewRequest
    }) => topicProposalService.reviewTopicTitle(publicId, payload),
    onSuccess: () => {
      // Invalidate lại danh sách và lịch sử
      queryClient.invalidateQueries({ queryKey: TOPIC_TITLE_QUERY_KEYS.all })
    },
  })
}

export function useTopicProposals() {
  // 1. Học kỳ
  const semestersQuery = useTopicProposalSemesters()
  const currentSemesterQuery = useTopicProposalCurrentSemester()

  // Ghép thêm học kỳ hiện tại nếu chưa nằm trong trang học kỳ đầu tiên
  const semesters = useMemo(() => {
    const list = semestersQuery.data ?? []
    const cur = currentSemesterQuery.data
    return cur && !list.some((item) => item.publicId === cur.publicId)
      ? [cur, ...list]
      : list
  }, [semestersQuery.data, currentSemesterQuery.data])

  const [selectedSemesterState, setSelectedSemesterState] = useState<string>('')
  // Đợi kiểm tra học kỳ hiện tại xong mới fallback sang học kỳ đầu tiên để chọn đúng kỳ có hạn
  const selectedSemesterId =
    selectedSemesterState ||
    currentSemesterQuery.data?.publicId ||
    (currentSemesterQuery.isPending ? '' : (semesters[0]?.publicId ?? ''))

  const selectedSemester =
    semesters.find((s) => s.publicId === selectedSemesterId) ??
    currentSemesterQuery.data

  const academicYears = useMemo(
    () => [
      ...new Set(
        semesters.map((item) => item.academicYear).filter(Boolean),
      ),
    ],
    [semesters],
  )

  const termsOfYear = useMemo(
    () =>
      semesters.filter(
        (item) => item.academicYear === selectedSemester?.academicYear,
      ),
    [semesters, selectedSemester?.academicYear],
  )

  const handleAcademicYearChange = (academicYear: string) => {
    const latestOfYear = semesters.find(
      (item) => item.academicYear === academicYear,
    )
    if (latestOfYear) {
      setSelectedSemesterState(latestOfYear.publicId)
      setCurrentPage(1)
    }
  }

  // 2. Deadline
  const deadlineQuery = useTopicTitleDeadline(selectedSemesterId || undefined)
  const deadlineInfo = useMemo(
    () => computeTopicDeadlineStatus(deadlineQuery.data),
    [deadlineQuery.data],
  )

  // 3. Danh sách yêu cầu theo học kỳ
  const requestsQuery = useTopicTitleRequests({
    semesterId: selectedSemesterId || undefined,
  })
  const requests = useMemo(
    () => requestsQuery.data ?? [],
    [requestsQuery.data],
  )

  // Danh sách sinh viên mình hướng dẫn (dùng chung API + cache với màn Duyệt đề cương)
  const studentsQuery = useSupervisorOutlineList({
    semesterId: selectedSemesterId || undefined,
  })

  // Mỗi đề tài lấy đơn gửi gần nhất; SV chưa có đơn nào → dòng "Chưa gửi"
  const { studentRows, noRequestRows } = useMemo(() => {
    const latestByTopic = new Map<string, TopicTitleHistoryResponse>()
    for (const req of requests) {
      const current = latestByTopic.get(req.topicPublicId)
      if (
        !current ||
        (Date.parse(req.requestedAt) || 0) > (Date.parse(current.requestedAt) || 0)
      ) {
        latestByTopic.set(req.topicPublicId, req)
      }
    }

    const seenTopics = new Set<string>()
    const noRequest: TopicProposalNoRequestRow[] = []
    for (const s of studentsQuery.data ?? []) {
      if (!s.topicPublicId || seenTopics.has(s.topicPublicId)) continue
      seenTopics.add(s.topicPublicId)
      if (latestByTopic.has(s.topicPublicId)) continue
      noRequest.push({
        kind: 'NO_REQUEST',
        topicPublicId: s.topicPublicId,
        studentPublicId: s.studentPublicId,
        studentCode: s.studentCode,
        studentName: s.studentName,
        currentTopicName: s.topicName || null,
      })
    }

    return {
      studentRows: [...latestByTopic.values(), ...noRequest] as TopicProposalRow[],
      noRequestRows: noRequest,
    }
  }, [requests, studentsQuery.data])

  // 4. Bộ lọc & tìm kiếm
  const [tabStatus, setTabStatus] = useState<TopicProposalTabStatus>('PENDING')
  const [searchQuery, setSearchQuery] = useState('')
  const [currentPage, setCurrentPage] = useState(1)

  // Modals
  const [approveTarget, setApproveTarget] =
    useState<TopicTitleHistoryResponse | null>(null)
  const [rejectTarget, setRejectTarget] =
    useState<TopicTitleHistoryResponse | null>(null)
  const [historyTarget, setHistoryTarget] =
    useState<TopicTitleHistoryResponse | null>(null)
  const [detailTarget, setDetailTarget] =
    useState<TopicTitleHistoryResponse | null>(null)

  // Mutation
  const reviewMutation = useReviewTopicTitle()

  // Counts
  const counts: TopicProposalCounts = useMemo(
    () =>
      topicProposalService.getCounts(
        requests,
        noRequestRows.length,
        studentRows.length,
      ),
    [requests, noRequestRows.length, studentRows.length],
  )

  // Filtered: tab trạng thái đơn → danh sách đơn; Chưa gửi / Tất cả → danh sách sinh viên
  const filtered = useMemo<TopicProposalRow[]>(() => {
    const q = searchQuery.trim().toLowerCase()
    const source: TopicProposalRow[] =
      tabStatus === ''
        ? studentRows
        : tabStatus === 'UNSUBMITTED'
          ? noRequestRows
          : requests.filter((item) => item.status === tabStatus)

    if (!q) return source
    return source.filter((item) => {
      const names = isNoRequestRow(item)
        ? [item.currentTopicName]
        : [item.newName, item.oldName]
      return (
        (item.studentName ?? '').toLowerCase().includes(q) ||
        (item.studentCode ?? '').toLowerCase().includes(q) ||
        names.some((name) => name?.toLowerCase().includes(q))
      )
    })
  }, [requests, studentRows, noRequestRows, searchQuery, tabStatus])

  // Pagination
  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE))
  const safePage = Math.min(Math.max(1, currentPage), totalPages)
  const startIdx = (safePage - 1) * PAGE_SIZE
  const endIdx = Math.min(startIdx + PAGE_SIZE, filtered.length)
  const pageData = filtered.slice(startIdx, endIdx)

  const handleConfirmApprove = async (publicId: string) => {
    const target = approveTarget || requests.find((p) => p.publicId === publicId)
    await reviewMutation.mutateAsync({
      publicId,
      payload: { decision: 'APPROVED' },
    })
    toast.success(
      `Đã duyệt tên đề tài cho sinh viên ${target?.studentName ?? ''} thành công!`,
    )
    setApproveTarget(null)
  }

  const handleConfirmReject = async (publicId: string) => {
    const target = rejectTarget || requests.find((p) => p.publicId === publicId)
    await reviewMutation.mutateAsync({
      publicId,
      payload: { decision: 'REJECTED' },
    })
    toast.success(
      `Đã từ chối yêu cầu tên đề tài của sinh viên ${target?.studentName ?? ''}!`,
    )
    setRejectTarget(null)
  }

  return {
    semesters,
    semestersLoading: semestersQuery.isLoading,
    selectedSemesterId,
    setSelectedSemesterId: setSelectedSemesterState,
    selectedSemester,
    academicYears,
    termsOfYear,
    handleAcademicYearChange,
    deadlineInfo,
    deadlineLoading: deadlineQuery.isLoading,
    isLoading:
      requestsQuery.isLoading ||
      ((tabStatus === '' || tabStatus === 'UNSUBMITTED') && studentsQuery.isLoading),
    isFetching: requestsQuery.isFetching,
    isError: requestsQuery.isError,
    refetch: requestsQuery.refetch,
    tabStatus,
    setTabStatus,
    searchQuery,
    setSearchQuery,
    currentPage: safePage,
    setCurrentPage,
    totalPages,
    counts,
    filtered,
    pageData,
    approveTarget,
    setApproveTarget,
    isApproving: reviewMutation.isPending && reviewMutation.variables?.payload.decision === 'APPROVED',
    rejectTarget,
    setRejectTarget,
    isRejecting: reviewMutation.isPending && reviewMutation.variables?.payload.decision === 'REJECTED',
    historyTarget,
    setHistoryTarget,
    detailTarget,
    setDetailTarget,
    handleConfirmApprove,
    handleConfirmReject,
  }
}
