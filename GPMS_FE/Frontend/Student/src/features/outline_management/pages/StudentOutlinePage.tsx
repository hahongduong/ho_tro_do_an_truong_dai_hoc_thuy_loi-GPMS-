import { useMemo, useRef, useState } from 'react'
import {
  AlertTriangle,
  Award,
  ChevronDown,
  Clock,
  FileUp,
  FileX,
  Send,
  UserCheck,
} from 'lucide-react'
import { useMyInfo } from '@/features/auth'
import { useCurrentSemester, useSemesters } from '@/features/registration_management'
import { toast } from '@/shared/components/feedback/toast.store'
import { Skeleton } from '@/shared/components/ui'
import { cn, formatDate, formatStudentSubmittedFileName } from '@/shared/utils'
import { OnlineOutlineEditorModal } from '../components/OnlineOutlineEditorModal'
import { SubmitOutlineFileModal } from '../components/SubmitOutlineFileModal'
import { useMyOutline, useSubmitOutline } from '../hooks/useOutlineManagement'
import {
  useConfirmInitialTitle,
  useMyTopicOverview,
  useRequestChangeTitle,
} from '../hooks/useTopicTitle'
import { extractOutlineFileName, isSafeFileUrl } from '../services/outline.service'
import type { OutlineStatus, SubmitOutlineRequest } from '../types/outline.types'
import {
  formatOutlineDeadlineName,
  getOutlineDeadlineBoxDisplay,
  getOutlineDeadlineDisplay,
  getOutlineSubmitState,
  hasDistinctTopicDeadline,
} from '../utils/outlineDeadline'

const selectClass =
  'h-10 w-full appearance-none rounded-lg border border-slate-200 bg-white pl-3 pr-10 text-[13px] font-bold text-slate-800 outline-none transition focus:border-blue-400 focus:ring-2 focus:ring-blue-100 disabled:cursor-not-allowed disabled:bg-slate-100 cursor-pointer'

const selectChevronClass =
  'pointer-events-none absolute right-4 top-1/2 -translate-y-1/2 text-slate-500'

const OUTLINE_STATUS_STYLE: Record<
  OutlineStatus,
  { label: string; badgeClassName: string }
> = {
  APPROVED: {
    label: 'Đã duyệt',
    badgeClassName: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  },
  REQUEST_CHANGES: {
    label: 'Yêu cầu chỉnh sửa',
    badgeClassName: 'bg-amber-50 text-amber-700 border-amber-200',
  },
  REJECTED: {
    label: 'Không đạt',
    badgeClassName: 'bg-rose-50 text-rose-700 border-rose-200',
  },
  PENDING: {
    label: 'Đang chờ duyệt',
    badgeClassName: 'bg-blue-50 text-[#1565C0] border-blue-200',
  },
}

export default function StudentOutlinePage() {
  const { data: user } = useMyInfo()
  const topicInputRef = useRef<HTMLTextAreaElement>(null)

  // 0. Bộ lọc Năm học & Học kỳ (đồng bộ với màn hình đăng ký GVHD)
  const { data: semester } = useCurrentSemester()
  const { data: semesters = [], isLoading: isLoadingSemesters } = useSemesters()

  const semesterOptions = useMemo(() => {
    if (
      semester &&
      !semesters.some((item) => item.publicId === semester.publicId)
    ) {
      return [semester, ...semesters]
    }
    return semesters
  }, [semester, semesters])

  const [userSelectedYear, setUserSelectedYear] = useState<string | null>(null)
  const [userSelectedSemesterId, setUserSelectedSemesterId] = useState<
    string | null
  >(null)

  const academicYears = useMemo(
    () =>
      Array.from(
        new Set(
          semesterOptions.map((item) => item.academicYear).filter(Boolean),
        ),
      ),
    [semesterOptions],
  )

  const selectedSemester = useMemo(() => {
    if (userSelectedSemesterId) {
      const matched = semesterOptions.find(
        (item) => item.publicId === userSelectedSemesterId,
      )
      if (matched) return matched
    }
    return semester ?? semesterOptions[0] ?? null
  }, [userSelectedSemesterId, semesterOptions, semester])

  const selectedAcademicYear =
    userSelectedYear && academicYears.includes(userSelectedYear)
      ? userSelectedYear
      : (selectedSemester?.academicYear ?? academicYears[0] ?? '')

  const termsOfYear = useMemo(() => {
    if (!selectedAcademicYear) return semesterOptions
    const filtered = semesterOptions.filter(
      (item) => item.academicYear === selectedAcademicYear,
    )
    return filtered.length > 0 ? filtered : semesterOptions
  }, [semesterOptions, selectedAcademicYear])

  const selectedSemesterPublicId = selectedSemester?.publicId ?? ''
  const semesterPublicId = selectedSemesterPublicId || undefined
  const isCurrentSemester =
    !semester?.publicId ||
    !semesterPublicId ||
    semesterPublicId === semester.publicId

  // 1. Lấy dữ liệu thật từ Backend (Overview đề tài & Đề cương theo học kỳ đang chọn)
  const {
    data: topicOverview,
    isPending: isTopicLoading,
    isError: isTopicError,
  } = useMyTopicOverview(semesterPublicId)
  const {
    data: outlineData,
    isPending: isOutlineLoading,
    isError: isOutlineError,
  } = useMyOutline(semesterPublicId)

  // 2. Mutations chốt tên, xin đổi tên và nộp/nộp lại đề cương
  const confirmMutation = useConfirmInitialTitle()
  const changeMutation = useRequestChangeTitle()
  const submitOutlineMutation = useSubmitOutline()
  const isMutating = confirmMutation.isPending || changeMutation.isPending

  // 3. Quản lý trạng thái nhập tên đề tài (derive trực tiếp từ server state, chỉ ghi đè khi user tự sửa)
  const pendingHistory = topicOverview?.histories?.find((h) => h.status === 'PENDING')
  const hasPendingRequest = Boolean(pendingHistory)
  const latestRejectedHistory =
    !hasPendingRequest && topicOverview?.histories?.[0]?.status === 'REJECTED'
      ? topicOverview.histories[0]
      : null

  const [editedTopic, setEditedTopic] = useState<string | null>(null)
  const [topicValidationError, setTopicValidationError] = useState<string | null>(null)
  const defaultTopic =
    pendingHistory?.newName ||
    topicOverview?.officialName ||
    topicOverview?.provisionalName ||
    ''
  const topic = editedTopic !== null ? editedTopic : defaultTopic

  const [fileModalOpen, setFileModalOpen] = useState<boolean>(false)
  const [editorModalOpen, setEditorModalOpen] = useState<boolean>(false)

  const handleEditorToast = (
    message: string,
    type: 'success' | 'warning' | 'error' = 'success',
  ) => {
    toast[type](message)
  }

  // 4. Các điều kiện nghiệp vụ dựa theo API response (GET /topic/my-title-history & GET /outline/my-outline)
  const hasTopic = Boolean(topicOverview?.topicPublicId)
  const isDisqualified =
    topicOverview?.status === 'DISQUALIFIED' || outlineData?.topicStatus === 'DISQUALIFIED'
  const disqualificationReason =
    outlineData?.disqualificationReason || topicOverview?.disqualificationReason
  const isTopicLockedStatus =
    Boolean(topicOverview?.status) && topicOverview?.status !== 'IN_PROGRESS'
  const isInitial =
    hasTopic &&
    (topicOverview?.currentStage === 'STAGE_1_ADVISOR_ASSIGNED' ||
      topicOverview?.currentStage === 'STAGE_2_TOPIC_CONFIRMED') &&
    !topicOverview?.officialName
  const isChange = hasTopic && topicOverview?.officialName != null && !hasPendingRequest

  // Chốt tên lần đầu dùng mốc CHOT_TEN_DE_TAI; đổi tên dùng mốc SV_CHINH_SUA_NOP_LAI_DE_CUONG
  const topicDeadlineLabel =
    topicOverview?.deadlineName ||
    (isChange
      ? 'Thời hạn nộp đề cương (áp dụng cho đổi tên đề tài)'
      : 'Thời hạn chốt tên đề tài')
  const deadlineDisplay = getOutlineDeadlineDisplay(topicOverview, {
    fallbackName: topicDeadlineLabel,
  })
  // Chỉ mở thao tác chốt tên / đổi tên khi deadlineStatus === 'OPEN'
  const isBlockedByDeadline = !deadlineDisplay.isOpenForStudent
  const canEditTopic =
    isCurrentSemester &&
    !isTopicLoading &&
    !isTopicError &&
    hasTopic &&
    !isTopicLockedStatus &&
    !hasPendingRequest &&
    (isInitial || isChange)
  const isTopicSubmitDisabled =
    !canEditTopic || isMutating || isBlockedByDeadline

  const handleAcademicYearChange = (nextAcademicYear: string) => {
    if (nextAcademicYear === selectedAcademicYear) return
    const termsInYear = semesterOptions.filter(
      (item) => item.academicYear === nextAcademicYear,
    )
    const nextSemester =
      termsInYear.find((item) => item.publicId === semester?.publicId) ??
      termsInYear[0]

    setUserSelectedYear(nextAcademicYear)
    setUserSelectedSemesterId(nextSemester?.publicId ?? null)
    setEditedTopic(null)
    setTopicValidationError(null)
    setFileModalOpen(false)
    setEditorModalOpen(false)
  }

  const handleSemesterChange = (nextSemesterPublicId: string) => {
    const matched = semesterOptions.find(
      (item) => item.publicId === nextSemesterPublicId,
    )
    if (matched?.academicYear) {
      setUserSelectedYear(matched.academicYear)
    }
    setUserSelectedSemesterId(nextSemesterPublicId)
    setEditedTopic(null)
    setTopicValidationError(null)
    setFileModalOpen(false)
    setEditorModalOpen(false)
  }

  const handleSaveTopic = () => {
    if (!canEditTopic || isBlockedByDeadline) {
      return
    }

    const val = topic.trim()
    if (!val) {
      setTopicValidationError('Vui lòng nhập tên đề tài!')
      topicInputRef.current?.focus()
      return
    }

    if (val.length > 500) {
      setTopicValidationError('Tên đề tài không được vượt quá 500 ký tự!')
      topicInputRef.current?.focus()
      return
    }

    if (isInitial) {
      setTopicValidationError(null)
      confirmMutation.mutate(
        { newName: val },
        {
          onSuccess: () => {
            setEditedTopic(null)
            setTopicValidationError(null)
          },
        },
      )
      return
    }

    if (
      topicOverview?.officialName &&
      val.toLowerCase() === topicOverview.officialName.trim().toLowerCase()
    ) {
      setTopicValidationError('Tên đề tài mới phải khác với tên hiện tại!')
      topicInputRef.current?.focus()
      return
    }

    setTopicValidationError(null)
    changeMutation.mutate(
      { newName: val },
      {
        onSuccess: () => {
          setEditedTopic(null)
          setTopicValidationError(null)
        },
      },
    )
  }

  const deadlineSource = outlineData ?? topicOverview
  const isDeadlineLoading = isOutlineLoading && isTopicLoading
  const isDeadlineError = isOutlineError && isTopicError
  const outlineSubmitState = getOutlineSubmitState(outlineData)
  const outlineDeadlineDisplay = outlineData
    ? outlineSubmitState.deadlineDisplay
    : getOutlineDeadlineDisplay(deadlineSource, {
      fallbackName: 'Thời hạn nộp đề cương',
    })
  const outlineDeadlineBox = getOutlineDeadlineBoxDisplay(deadlineSource)
  const showAdditionalTopicDeadline =
    !isTopicLoading &&
    !isTopicError &&
    !isOutlineLoading &&
    !isOutlineError &&
    hasDistinctTopicDeadline(topicOverview, outlineData)
  const canSubmitOutline =
    isCurrentSemester &&
    !isOutlineLoading &&
    !isOutlineError &&
    outlineSubmitState.canSubmit

  const handleFileSubmit = (payload: SubmitOutlineRequest) => {
    submitOutlineMutation.mutate(payload, {
      onSuccess: () => {
        setFileModalOpen(false)
      },
    })
  }

  const handleOnlineEditorSubmit = (payload: { file: File; title?: string }) => {
    submitOutlineMutation.mutate(
      {
        file: payload.file,
        title: payload.title,
        submissionNote: 'Soạn và nộp từ hệ thống trực tuyến',
      },
      {
        onSuccess: () => {
          setEditorModalOpen(false)
        },
      },
    )
  }

  const renderOutlineStatusBadge = (
    status: OutlineStatus,
    statusDescription?: string | null,
    reviewedAt?: string | null,
  ) => {
    const config = OUTLINE_STATUS_STYLE[status] ?? OUTLINE_STATUS_STYLE.PENDING
    return (
      <div className="flex flex-col items-start gap-1">
        <span
          className={cn(
            'inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold border',
            config.badgeClassName,
          )}
        >
          {statusDescription || config.label}
        </span>
        {reviewedAt && (
          <span className="text-[11px] text-slate-500 font-medium">
            {formatDate(reviewedAt, 'full')}
          </span>
        )}
      </div>
    )
  }

  const studentMeta = {
    name:
      outlineData?.studentName ||
      user?.name?.trim() ||
      topicOverview?.histories?.[0]?.studentName ||
      '',
    mssv:
      outlineData?.studentCode || topicOverview?.histories?.[0]?.studentCode || '',
    className: '',
    department: '',
    mentor: deadlineSource?.lecturerName || '',
  }

  const outlineHistories = outlineData?.histories ?? []

  return (
    <div className="w-full max-w-full space-y-4">
      {isDisqualified && (
        <div
          role="alert"
          className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-xs text-rose-800 flex items-start gap-3 shadow-xs"
        >
          <AlertTriangle size={18} className="text-rose-600 shrink-0 mt-0.5" />
          <div className="space-y-1">
            <p className="font-bold text-sm text-rose-900">Đề tài đã bị đình chỉ (DISQUALIFIED)</p>
            <p className="text-rose-700">
              Bạn đã bị dừng thực hiện đồ án trong học kỳ này.
              {disqualificationReason ? ` Lý do: ${disqualificationReason}` : ''}
            </p>
          </div>
        </div>
      )}

      {/* 1. Khối thông tin đề cương (Tầng 1: Bộ lọc Năm học/Học kỳ + Hạn nộp đề cương · Tầng 2: Tên đề tài, GV phụ trách, Nút thao tác) */}
      <div className="rounded-xl border border-slate-200/90 bg-white shadow-xs">
        {/* Tầng 1: Bộ lọc năm học / học kỳ + ô hạn nộp đề cương */}
        <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-3 px-4 sm:px-5 py-3.5 border-b border-slate-100">
          <div className="flex flex-wrap items-center gap-3">
            {/* Lọc theo năm học */}
            <div className="relative w-40">
              <select
                id="outline-academic-year"
                aria-label="Năm học"
                value={selectedAcademicYear}
                onChange={(event) => handleAcademicYearChange(event.target.value)}
                disabled={isLoadingSemesters || academicYears.length === 0}
                className={selectClass}
              >
                {academicYears.length === 0 ? (
                  <option value="">Chưa có năm học</option>
                ) : (
                  academicYears.map((year) => (
                    <option key={year} value={year}>
                      {year.replace('-', '–')}
                    </option>
                  ))
                )}
              </select>
              <ChevronDown size={16} className={selectChevronClass} />
            </div>

            {/* Lọc theo học kỳ */}
            <div className="relative w-40">
              <select
                id="outline-semester"
                aria-label="Học kỳ"
                value={selectedSemesterPublicId}
                onChange={(event) => handleSemesterChange(event.target.value)}
                disabled={isLoadingSemesters || termsOfYear.length === 0}
                className={selectClass}
              >
                {termsOfYear.map((item) => (
                  <option key={item.publicId} value={item.publicId}>
                    {item.term?.trim() || item.name}
                  </option>
                ))}
              </select>
              <ChevronDown size={16} className={selectChevronClass} />
            </div>
          </div>

          {/* Hạn nộp đề cương (1 ô ngang hàng với 2 ô lọc, giống Hạn đăng ký) */}
          <div
            id="outlineDeadlineText"
            className="min-h-10 rounded-lg border border-slate-200 bg-white px-3.5 py-2 flex flex-wrap items-center gap-2 text-[13px] min-w-0"
          >
            <Clock size={15} className="shrink-0 text-slate-500" />
            <span className="font-semibold text-slate-500 whitespace-nowrap">
              {formatOutlineDeadlineName(
                deadlineSource?.deadlineName,
                'Hạn nộp đề cương',
              )}
              :
            </span>
            {isDeadlineLoading ? (
              <Skeleton className="h-4 w-44" />
            ) : isDeadlineError ? (
              <span className="font-medium text-rose-600">
                Không tải được thời hạn nộp.
              </span>
            ) : (
              <>
                <span className="font-bold text-slate-800 leading-snug">
                  {outlineDeadlineBox.rangeText}
                </span>
                <span className="hidden sm:inline-block h-4 w-px bg-slate-200" />
                <span
                  className={cn(
                    'inline-flex w-fit items-center px-2 py-0.5 rounded-full text-[11px] font-semibold whitespace-nowrap',
                    outlineDeadlineBox.badgeClassName,
                  )}
                >
                  {outlineDeadlineBox.countdownLabel}
                </span>
              </>
            )}
          </div>
        </div>

        {/* Tầng 2: Tên đề tài, giảng viên phụ trách & nút tải tệp lên */}
        <div className="px-4 sm:px-5 py-3.5 sm:py-4 grid grid-cols-1 lg:grid-cols-[minmax(0,1.8fr)_minmax(0,1.2fr)_auto] items-stretch divide-y lg:divide-y-0 lg:divide-x divide-slate-100 gap-4 lg:gap-0">
          {/* Cột 1: Tên đề tài tốt nghiệp & Gửi yêu cầu */}
          <form
            id="topic-container"
            noValidate
            onSubmit={(e) => {
              e.preventDefault()
              handleSaveTopic()
            }}
            className="lg:pr-4 xl:pr-5"
          >
            <div className="min-h-[28px] flex items-center justify-between gap-2 mb-2 flex-wrap">
              <label
                htmlFor="outlineTopicInput"
                className="text-xs font-bold text-slate-700 flex items-center gap-1.5 flex-wrap"
              >
                <Award size={14} className="text-[#1565C0] shrink-0" />
                <span>
                  {isInitial
                    ? 'Chốt tên đề tài chính thức'
                    : isChange
                      ? 'Yêu cầu đổi tên đề tài'
                      : 'Tên đề tài tốt nghiệp'}
                </span>
                {hasPendingRequest && (
                  <span className="rounded-full bg-amber-50 px-2 py-0.5 text-[10.5px] font-semibold text-amber-800 border border-amber-200">
                    Đang chờ GVHD duyệt tên đề tài
                  </span>
                )}
              </label>

              <div className="flex items-center gap-2.5 ml-auto flex-wrap justify-end">
                {showAdditionalTopicDeadline && (
                  <span
                    id="topicDeadlineText"
                    className={cn(
                      'inline-flex items-center gap-1 text-[11.5px] font-semibold whitespace-nowrap',
                      deadlineDisplay.toneClassName,
                    )}
                  >
                    <Clock size={12} className="shrink-0" />
                    <span>
                      {formatOutlineDeadlineName(
                        topicOverview?.deadlineName,
                        'Hạn chốt tên đề tài',
                      )}
                      : {deadlineDisplay.text}
                    </span>
                  </span>
                )}
                <button
                  type="submit"
                  disabled={isTopicSubmitDisabled}
                  className="h-7 px-2.5 rounded-lg bg-[#1565C0] hover:bg-[#0D47A1] disabled:bg-slate-200 disabled:text-slate-400 disabled:cursor-not-allowed text-white text-[11px] font-bold tracking-wide uppercase transition cursor-pointer shadow-2xs inline-flex items-center justify-center gap-1 shrink-0 whitespace-nowrap"
                >
                  <Send size={12} className="shrink-0" />
                  <span>
                    {isMutating
                      ? 'Đang gửi...'
                      : isInitial
                        ? 'Chốt tên đề tài'
                        : 'Gửi yêu cầu'}
                  </span>
                </button>
              </div>
            </div>

            {isTopicLoading ? (
              <Skeleton className="h-14 w-full rounded-lg" />
            ) : isTopicError ? (
              <div className="rounded-lg bg-rose-50 border border-rose-200 p-2.5 text-xs text-rose-700">
                Không tải được thông tin đề tài từ máy chủ. Vui lòng thử lại sau.
              </div>
            ) : isDisqualified ? (
              <div
                role="alert"
                className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 space-y-1"
              >
                <p className="font-bold flex items-center gap-1.5">
                  <AlertTriangle size={14} className="text-rose-600 shrink-0" />
                  <span>Đề tài đã bị đình chỉ (DISQUALIFIED)</span>
                </p>
                <p className="text-[11px] text-rose-700">
                  Bạn đã bị dừng thực hiện đồ án trong học kỳ này. Lý do:{' '}
                  {disqualificationReason || 'Không xác định'}
                </p>
              </div>
            ) : !hasTopic ? (
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200 text-xs text-slate-600">
                Bạn chưa nằm trong danh sách sinh viên thực hiện đồ án của học kỳ này.
              </div>
            ) : (
              <div className="space-y-1.5">
                <textarea
                  id="outlineTopicInput"
                  ref={topicInputRef}
                  rows={2}
                  value={topic}
                  aria-invalid={Boolean(topicValidationError)}
                  disabled={
                    hasPendingRequest ||
                    isMutating ||
                    isTopicLockedStatus ||
                    isBlockedByDeadline ||
                    (!isInitial && !isChange)
                  }
                  onChange={(e) => {
                    setEditedTopic(e.target.value)
                    if (topicValidationError) {
                      setTopicValidationError(null)
                    }
                  }}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) {
                      e.preventDefault()
                      handleSaveTopic()
                    }
                  }}
                  placeholder={
                    isInitial
                      ? 'Nhập tên đề tài chính thức lần đầu...'
                      : 'Nhập tên đề tài mới...'
                  }
                  className={cn(
                    'w-full px-3 py-2 rounded-lg border bg-white font-medium text-xs sm:text-[13px] text-slate-900 leading-snug focus:outline-hidden focus:ring-2 disabled:bg-slate-50 disabled:text-slate-500 disabled:cursor-not-allowed transition resize-y min-h-[54px]',
                    topicValidationError
                      ? 'border-[#DC2626] focus:border-[#DC2626] focus:ring-[#DC2626]/20'
                      : 'border-slate-300 focus:border-[#1565C0] focus:ring-[#1565C0]/20',
                  )}
                />

                {topicValidationError && (
                  <p role="alert" className="text-xs font-semibold text-[#DC2626]">
                    {topicValidationError}
                  </p>
                )}

                {isBlockedByDeadline && deadlineDisplay.lockedReason && (
                  <p className="text-xs font-medium text-rose-700">
                    {deadlineDisplay.lockedReason}
                  </p>
                )}

                {isTopicLockedStatus && !isDisqualified && (
                  <p className="text-xs font-medium text-slate-600">
                    Đề tài hiện ở trạng thái {topicOverview?.status}, không thể chỉnh sửa tên đề tài.
                  </p>
                )}

                {hasPendingRequest && pendingHistory?.oldName && (
                  <div className="rounded-md bg-amber-50 border border-amber-200 px-2.5 py-1.5 text-[11.5px] text-amber-800 wrap-break-word">
                    <span className="font-medium">Tên hiện tại: </span>
                    <span className="font-semibold text-amber-950">
                      {pendingHistory.oldName}
                    </span>
                  </div>
                )}

                {latestRejectedHistory && (
                  <div className="rounded-md bg-rose-50 border border-rose-200 px-2.5 py-1.5 text-[11.5px] text-rose-800">
                    Yêu cầu tên đề tài "{latestRejectedHistory.newName}" đã bị GVHD từ chối. Vui lòng chỉnh sửa và gửi lại.
                  </div>
                )}

                {!hasPendingRequest && topicOverview?.officialName && (
                  <div className="pt-0.5 text-xs leading-snug wrap-break-word">
                    <span className="text-slate-500 font-medium">Tên chính thức: </span>
                    <span className="text-slate-800 font-semibold">
                      {topicOverview.officialName}
                    </span>
                  </div>
                )}

                {!hasPendingRequest &&
                  !topicOverview?.officialName &&
                  topicOverview?.provisionalName && (
                    <div className="pt-0.5 text-xs leading-snug wrap-break-word">
                      <span className="text-slate-500 font-medium">
                        Tên dự kiến khi đăng ký GVHD:{' '}
                      </span>
                      <span className="text-slate-700 italic">
                        {topicOverview.provisionalName}
                      </span>
                    </div>
                  )}
              </div>
            )}
          </form>

          {/* Cột 2: Giảng viên phụ trách */}
          <div className="pt-4 lg:pt-0 lg:px-4 xl:px-5">
            <div className="min-h-[28px] flex items-center mb-2">
              <h2 className="text-xs font-bold text-slate-700 flex items-center gap-1.5">
                <UserCheck size={14} className="text-[#1565C0] shrink-0" />
                <span>Giảng viên phụ trách</span>
              </h2>
            </div>

            {isDeadlineLoading ? (
              <div className="space-y-2">
                <Skeleton className="h-4 w-52" />
                <Skeleton className="h-4 w-40" />
              </div>
            ) : (
              <div className="text-xs text-slate-600 space-y-1.5">
                <div>
                  Giảng viên hướng dẫn:{' '}
                  <strong className="text-slate-900 font-semibold">
                    {deadlineSource?.lecturerName || 'Chưa phân công'}
                  </strong>
                </div>
                {deadlineSource?.coLecturerName && (
                  <div>
                    Đồng GVHD:{' '}
                    <strong className="text-slate-800 font-medium">
                      {deadlineSource.coLecturerName}
                    </strong>
                  </div>
                )}
                <div>
                  Giáo viên nhận xét:{' '}
                  <strong className="text-slate-900 font-semibold">
                    {isOutlineLoading
                      ? 'Đang tải...'
                      : outlineData?.reviewerName || 'Chưa phân công'}
                  </strong>
                </div>
                {topicOverview?.currentStageDescription && (
                  <div className="text-[11px] text-slate-500">
                    Giai đoạn:{' '}
                    <span className="text-slate-700 font-medium">
                      {topicOverview.currentStageDescription}
                    </span>
                  </div>
                )}
                {!isCurrentSemester ? (
                  <p className="text-[11.5px] font-medium rounded-md px-2.5 py-1.5 mt-1.5 border leading-snug bg-slate-50 text-slate-600 border-slate-200">
                    Chỉ có thể chốt tên hoặc nộp đề cương trong học kỳ hiện tại.
                  </p>
                ) : (
                  !isOutlineLoading &&
                  !isOutlineError &&
                  !outlineSubmitState.canSubmit &&
                  (outlineSubmitState.reason || outlineDeadlineDisplay.lockedReason) && (
                    <p
                      className={cn(
                        'text-[11.5px] font-medium rounded-md px-2.5 py-1.5 mt-1.5 border leading-snug',
                        outlineData?.status === 'APPROVED'
                          ? 'bg-emerald-50 text-emerald-800 border-emerald-200'
                          : 'bg-amber-50 text-amber-800 border-amber-200',
                      )}
                    >
                      {outlineSubmitState.reason || outlineDeadlineDisplay.lockedReason}
                    </p>
                  )
                )}
              </div>
            )}
          </div>

          {/* Cột 3: TẢI TỆP LÊN & SOẠN TRỰC TUYẾN (Mỗi nút 1 dòng, cùng 1 ô thẳng hàng) */}
          <div className="pt-4 lg:pt-0 lg:pl-4 xl:pl-5 flex flex-col justify-center items-stretch gap-2 shrink-0">
            <button
              type="button"
              id="openSubmitModalBtn"
              disabled={!canSubmitOutline || submitOutlineMutation.isPending}
              onClick={() => setFileModalOpen(true)}
              className="w-full inline-flex items-center justify-center gap-1.5 px-4 h-9 rounded-lg border border-[#1565C0] text-[#1565C0] bg-blue-50/40 hover:bg-blue-50 disabled:border-slate-200 disabled:text-slate-400 disabled:bg-slate-100 disabled:cursor-not-allowed font-semibold text-xs tracking-wide uppercase transition-colors cursor-pointer shadow-2xs whitespace-nowrap"
            >
              <FileUp size={14} className="shrink-0" />
              <span id="submitBtnText">TẢI TỆP LÊN</span>
            </button>
          </div>
        </div>
      </div>

      {/* 3. Lịch sử nộp đề cương */}
      <div className="bg-white rounded-xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="px-5 py-3.5 border-b border-slate-100 flex items-center justify-between gap-3 flex-wrap">
          <div className="flex items-center gap-2">
            <Clock size={16} className="text-[#1565C0]" />
            <h2 className="text-xs sm:text-[13px] font-bold text-slate-900" id="historyHeaderTitle">
              Lịch sử nộp đề cương
            </h2>
          </div>
        </div>

        {!isOutlineLoading &&
          !isOutlineError &&
          (outlineData?.reviewFeedback || outlineData?.advisorFeedback) && (
            <div className="px-5 py-3 bg-slate-50/60 border-b border-slate-100 grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
              {outlineData.reviewFeedback && (
                <div className="rounded-lg bg-white border border-slate-200/80 p-3 space-y-1">
                  <div className="font-semibold text-slate-700">
                    Nhận xét của GV thẩm định
                    {outlineData.reviewerName ? ` (${outlineData.reviewerName})` : ''}:
                  </div>
                  <p className="text-slate-600 leading-relaxed wrap-break-word">
                    {outlineData.reviewFeedback}
                  </p>
                </div>
              )}
              {outlineData.advisorFeedback && (
                <div className="rounded-lg bg-white border border-slate-200/80 p-3 space-y-1">
                  <div className="font-semibold text-slate-700">
                    Nhận xét của GVHD
                    {outlineData.lecturerName ? ` (${outlineData.lecturerName})` : ''}:
                  </div>
                  <p className="text-slate-600 leading-relaxed wrap-break-word">
                    {outlineData.advisorFeedback}
                  </p>
                </div>
              )}
            </div>
          )}

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs sm:text-[13px] text-slate-600 border-collapse">
            <thead className="bg-slate-50/70 text-[12px] font-bold text-slate-700 border-b border-slate-100">
              <tr>
                <th className="py-3 px-5 font-semibold text-slate-700">Thời gian nộp</th>
                <th className="py-3 px-5 font-semibold text-slate-700">Tên tệp</th>
                <th className="py-3 px-5 font-semibold text-slate-700">Trạng thái</th>
                <th className="py-3 px-5 font-semibold text-slate-700">Thời gian xử lý của GVNX</th>
                <th className="py-3 px-5 font-semibold text-slate-700">Nhận xét của GVNX</th>
                <th className="py-3 px-5 font-semibold text-slate-700">Nhận xét của GVHD</th>
              </tr>
            </thead>
            <tbody id="submissions-table-body" className="divide-y divide-slate-100 bg-white">
              {isOutlineLoading ? (
                Array.from({ length: 2 }).map((_, idx) => (
                  <tr key={idx}>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-28" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-48" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-5 w-24 rounded-full" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-28" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-44" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-40" /></td>
                  </tr>
                ))
              ) : isOutlineError ? (
                <tr>
                  <td colSpan={6} className="py-8 px-5 text-center text-rose-600 text-xs font-medium">
                    Không tải được lịch sử nộp đề cương từ máy chủ. Vui lòng thử lại sau.
                  </td>
                </tr>
              ) : outlineHistories.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-10 px-5 text-center text-slate-400 text-xs">
                    <FileX size={32} className="text-slate-300 mx-auto mb-2" />
                    Chưa có lần nộp đề cương nào trong học kỳ này.
                  </td>
                </tr>
              ) : (
                outlineHistories.map((row) => {
                  const canOpenFile = isSafeFileUrl(row.outlineHistoryFile)
                  const displayFileName = formatStudentSubmittedFileName(
                    studentMeta.name,
                    extractOutlineFileName(row.outlineHistoryFile),
                  )
                  const rowAdvisorFeedback = row.advisorFeedback?.trim() || null

                  const reviewerFeedbackText = row.reviewFeedback?.trim() || '—'

                  return (
                    <tr key={row.publicId} className="hover:bg-slate-50/60 transition-colors">
                      <td className="py-3.5 px-5 font-normal text-slate-900 whitespace-nowrap">
                        {formatDate(row.submittedAt, 'full') || '—'}
                      </td>
                      <td className="py-3.5 px-5 font-normal text-slate-900">
                        <div>
                          {canOpenFile ? (
                            <a
                              href={row.outlineHistoryFile}
                              target="_blank"
                              rel="noopener noreferrer"
                              title="Xem đề cương"
                              className="hover:text-[#1565C0] hover:underline font-medium break-all"
                            >
                              {displayFileName}
                            </a>
                          ) : (
                            <span className="font-medium break-all">{displayFileName}</span>
                          )}
                        </div>
                        {row.submissionNote && (
                          <div className="text-[11px] text-slate-500 mt-0.5 wrap-break-word">
                            Ghi chú: {row.submissionNote}
                          </div>
                        )}
                      </td>
                      <td className="py-3.5 px-5 whitespace-nowrap">
                        {renderOutlineStatusBadge(
                          row.status,
                          row.statusDescription,
                        )}
                      </td>
                      <td className="py-3.5 px-5 font-normal text-slate-900 whitespace-nowrap">
                        {formatDate(row.reviewedAt, 'full') || '-'}
                      </td>
                      <td className="py-3.5 px-5 font-normal text-slate-800 max-w-[280px]">
                        <div className="text-slate-600 text-xs leading-relaxed wrap-break-word">
                          {reviewerFeedbackText}
                        </div>
                      </td>
                      <td className="py-3.5 px-5 font-normal text-slate-700 text-xs leading-relaxed max-w-[280px] wrap-break-word">
                        {rowAdvisorFeedback || '—'}
                      </td>
                    </tr>
                  )
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

      <SubmitOutlineFileModal
        open={fileModalOpen}
        isSubmitting={submitOutlineMutation.isPending}
        onClose={() => setFileModalOpen(false)}
        onSubmitFile={handleFileSubmit}
      />

      <OnlineOutlineEditorModal
        open={editorModalOpen}
        isSubmitting={submitOutlineMutation.isPending}
        defaultTopicVi={
          outlineData?.topicName ||
          topicOverview?.officialName ||
          topicOverview?.provisionalName ||
          ''
        }
        termLabel={deadlineSource?.deadlineName || 'Học kỳ hiện tại'}
        studentMeta={studentMeta}
        onClose={() => setEditorModalOpen(false)}
        onSubmit={handleOnlineEditorSubmit}
        onToast={handleEditorToast}
      />
    </div>
  )
}
