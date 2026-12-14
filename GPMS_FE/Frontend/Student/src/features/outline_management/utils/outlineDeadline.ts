import { isApiError } from '@/shared/types'
import { formatDate, parseDate } from '@/shared/utils'
import { OUTLINE_ERROR_CODES, type ThesisOutlineResponse } from '../types/outline.types'
import type { StudentTopicOverviewResponse } from '../types/topicTitle.types'

export interface OutlineDeadlineDisplay {
  text: string
  toneClassName: string
  isOpenForStudent: boolean
  lockedReason: string | null
}

export interface OutlineDeadlineDisplayOptions {
  /** Nhãn mặc định khi BE chưa trả `deadlineName` (ví dụ khi `NOT_CONFIGURED`). */
  fallbackName?: string
}

export interface OutlineSubmitState {
  canSubmit: boolean
  reason: string | null
  deadlineDisplay: OutlineDeadlineDisplay
}

type OutlineDeadlineInput = Pick<
  StudentTopicOverviewResponse,
  'deadlineStartDate' | 'deadlineEndDate' | 'deadlineStatus'
> & {
  deadlineName?: string | null
}

/** Chuẩn hóa nhãn hiển thị tên mốc thời hạn từ BE. */
export function formatOutlineDeadlineName(
  deadlineName?: string | null,
  fallbackName: string = 'Thời hạn nộp',
): string {
  const trimmed = deadlineName?.trim()
  if (!trimmed) {
    return fallbackName.trim() || 'Thời hạn nộp'
  }
  if (/^Hạn sinh viên chỉnh sửa\s*&\s*nộp lại đề cương$/i.test(trimmed)) {
    return 'Hạn nộp đề cương'
  }
  return trimmed
}

function getDeadlineDisplayLabel(
  overview?: OutlineDeadlineInput | null,
  options?: OutlineDeadlineDisplayOptions,
): string {
  return formatOutlineDeadlineName(overview?.deadlineName, options?.fallbackName)
}

function toSentenceLowerPrefix(label: string): string {
  if (!label) return 'thời hạn nộp'
  return label.charAt(0).toLowerCase() + label.slice(1)
}

export interface OutlineDeadlineBoxDisplay {
  rangeText: string
  countdownLabel: string
  badgeClassName: string
}

function formatDurationByHoursMinutes(totalMinutes: number): string {
  if (totalMinutes <= 0) {
    return 'dưới 1 phút'
  }

  const days = Math.floor(totalMinutes / (60 * 24))
  const hours = Math.floor((totalMinutes % (60 * 24)) / 60)
  const minutes = totalMinutes % 60

  if (days > 0) {
    return `${days} ngày ${hours} giờ ${minutes} phút`
  }

  if (hours > 0) {
    return `${hours} giờ ${minutes} phút`
  }

  return `${minutes} phút`
}

/**
 * Định dạng thông tin hạn nộp đề cương theo UI dạng 1 ô (giống Hạn đăng ký):
 * gồm khoảng ngày giờ (`HH:mm dd/MM/yyyy`) và badge đếm ngược theo ngày/giờ/phút.
 */
export function getOutlineDeadlineBoxDisplay(
  overview?: OutlineDeadlineInput | null,
): OutlineDeadlineBoxDisplay {
  const startText = formatDate(overview?.deadlineStartDate, 'full')
  const endText = formatDate(overview?.deadlineEndDate, 'full')
  const rangeText =
    startText && endText
      ? `${startText} – ${endText}`
      : endText
        ? `Đến ${endText}`
        : startText
          ? `Từ ${startText} (chưa có hạn cuối)`
          : 'Chưa thiết lập'

  if (!overview || overview.deadlineStatus === 'NOT_CONFIGURED') {
    return {
      rangeText: 'Chưa thiết lập',
      countdownLabel: 'Chưa thiết lập',
      badgeClassName: 'bg-slate-100 text-slate-600',
    }
  }

  if (overview.deadlineStatus === 'INACTIVE') {
    return {
      rangeText,
      countdownLabel: 'Chưa kích hoạt',
      badgeClassName: 'bg-slate-100 text-slate-600',
    }
  }

  const now = Date.now()
  const parsedStart = parseDate(overview.deadlineStartDate)
  const parsedEnd = parseDate(overview.deadlineEndDate)

  if (overview.deadlineStatus === 'CLOSED') {
    return {
      rangeText,
      countdownLabel: 'Đã hết hạn',
      badgeClassName: 'bg-rose-50 text-rose-700',
    }
  }

  if (overview.deadlineStatus === 'NOT_STARTED') {
    if (parsedStart && parsedStart.getTime() > now) {
      const diffMinutes = Math.max(
        1,
        Math.ceil((parsedStart.getTime() - now) / (1000 * 60)),
      )
      return {
        rangeText,
        countdownLabel: `Mở sau ${formatDurationByHoursMinutes(diffMinutes)}`,
        badgeClassName: 'bg-amber-50 text-amber-700',
      }
    }
    return {
      rangeText,
      countdownLabel: 'Chưa mở',
      badgeClassName: 'bg-amber-50 text-amber-700',
    }
  }

  if (overview.deadlineStatus === 'EXTENDED') {
    if (parsedEnd && parsedEnd.getTime() > now) {
      const diffMinutes = Math.floor(
        Math.max(0, parsedEnd.getTime() - now) / (1000 * 60),
      )
      return {
        rangeText,
        countdownLabel: `Gia hạn chấm · Còn ${formatDurationByHoursMinutes(diffMinutes)}`,
        badgeClassName: 'bg-amber-50 text-amber-700',
      }
    }
    return {
      rangeText,
      countdownLabel: 'Đang gia hạn chấm',
      badgeClassName: 'bg-amber-50 text-amber-700',
    }
  }

  if (overview.deadlineStatus === 'OPEN') {
    if (parsedEnd) {
      if (now > parsedEnd.getTime()) {
        return {
          rangeText,
          countdownLabel: 'Đã hết hạn',
          badgeClassName: 'bg-rose-50 text-rose-700',
        }
      }
      const diffMinutes = Math.floor(
        Math.max(0, parsedEnd.getTime() - now) / (1000 * 60),
      )
      return {
        rangeText,
        countdownLabel: `Còn ${formatDurationByHoursMinutes(diffMinutes)}`,
        badgeClassName: 'bg-blue-50 text-[#1565C0]',
      }
    }
    return {
      rangeText,
      countdownLabel: 'Đang mở',
      badgeClassName: 'bg-blue-50 text-[#1565C0]',
    }
  }

  return {
    rangeText,
    countdownLabel: 'Chưa thiết lập',
    badgeClassName: 'bg-slate-100 text-slate-600',
  }
}

/**
 * Chuyển thông tin mốc thời hạn từ BE (`CHOT_TEN_DE_TAI` khi chốt tên lần đầu,
 * `SV_CHINH_SUA_NOP_LAI_DE_CUONG` khi đổi tên đề tài / nộp đề cương) sang nhãn hiển thị
 * và lý do khóa theo `deadlineName` / `deadlineStatus`.
 */
export function getOutlineDeadlineDisplay(
  overview?: OutlineDeadlineInput | null,
  options?: OutlineDeadlineDisplayOptions,
): OutlineDeadlineDisplay {
  const label = getDeadlineDisplayLabel(overview, options)
  const lowerLabel = toSentenceLowerPrefix(label)

  if (!overview) {
    return {
      text: 'Chưa cấu hình thời hạn nộp',
      toneClassName: 'text-slate-500',
      isOpenForStudent: false,
      lockedReason: `Học kỳ hiện tại chưa được cấu hình ${lowerLabel}.`,
    }
  }

  const start = formatDate(overview.deadlineStartDate, 'full')
  const end = formatDate(overview.deadlineEndDate, 'full')

  switch (overview.deadlineStatus) {
    case 'OPEN':
      return {
        text:
          start && end
            ? `Từ ${start} đến ${end} (Đang mở)`
            : end
              ? `Đến ${end} (Đang mở)`
              : 'Đang mở',
        toneClassName: 'text-amber-800',
        isOpenForStudent: true,
        lockedReason: null,
      }
    case 'EXTENDED':
      return {
        text: end
          ? `Đã hết hạn nộp — Đang trong thời gian gia hạn chấm của giảng viên (đến ${end})`
          : 'Đã hết hạn nộp — Đang trong thời gian gia hạn chấm của giảng viên',
        toneClassName: 'text-amber-700',
        isOpenForStudent: false,
        lockedReason: end
          ? `Đã hết ${lowerLabel} cho sinh viên (đang gia hạn chấm cho giảng viên đến ${end}).`
          : `Đã hết ${lowerLabel} cho sinh viên (đang gia hạn chấm cho giảng viên).`,
      }
    case 'NOT_STARTED':
      return {
        text:
          start && end
            ? `Chưa mở (Mở từ ${start} - Đóng lúc ${end})`
            : start
              ? `Chưa mở (Mở từ ${start})`
              : 'Chưa đến thời gian mở nộp',
        toneClassName: 'text-slate-600',
        isOpenForStudent: false,
        lockedReason: start
          ? `${label} chưa mở (Mở từ ${start}).`
          : `Chưa đến ${lowerLabel}.`,
      }
    case 'CLOSED':
      return {
        text: end ? `Đã hết hạn (${end})` : 'Đã hết hạn',
        toneClassName: 'text-rose-700',
        isOpenForStudent: false,
        lockedReason: null,
      }
    case 'NOT_CONFIGURED':
    case 'INACTIVE':
    default:
      return {
        text: 'Chưa cấu hình thời hạn nộp',
        toneClassName: 'text-slate-500',
        isOpenForStudent: false,
        lockedReason: `Học kỳ hiện tại chưa được cấu hình ${lowerLabel}.`,
      }
  }
}


/** Trạng thái mốc mà khi nộp đề cương không chặn: chưa tới giờ bắt đầu / chưa thiết lập / để trống giờ bắt đầu. */
const OUTLINE_SUBMIT_UNRESTRICTED_STATUSES = new Set(['NOT_STARTED', 'NOT_CONFIGURED', 'INACTIVE'])

function isOutlineSubmitUnrestricted(overview?: OutlineDeadlineInput | null): boolean {
  return !overview || OUTLINE_SUBMIT_UNRESTRICTED_STATUSES.has(overview.deadlineStatus ?? 'NOT_CONFIGURED')
}

function isPastEndDate(endDate?: string | null): boolean {
  const parsedEnd = parseDate(endDate)
  return parsedEnd != null && Date.now() > parsedEnd.getTime()
}

/**
 * Hiển thị hạn nộp đề cương: không kiểm tra giờ bắt đầu, chỉ khóa khi đã quá giờ kết thúc (nếu có).
 * Mốc chưa thiết lập / chưa đặt giờ kết thúc thì sinh viên vẫn nộp được.
 */
export function getOutlineSubmissionDeadlineDisplay(
  overview?: OutlineDeadlineInput | null,
  options?: OutlineDeadlineDisplayOptions,
): OutlineDeadlineDisplay {
  if (!isOutlineSubmitUnrestricted(overview)) {
    return getOutlineDeadlineDisplay(overview, options)
  }
  const end = formatDate(overview?.deadlineEndDate, 'full')
  if (isPastEndDate(overview?.deadlineEndDate)) {
    return {
      text: end ? `Đã hết hạn (${end})` : 'Đã hết hạn',
      toneClassName: 'text-rose-700',
      isOpenForStudent: false,
      lockedReason: null,
    }
  }
  return {
    text: end ? `Đến ${end} (Đang mở)` : 'Đang mở (không giới hạn thời gian)',
    toneClassName: 'text-amber-800',
    isOpenForStudent: true,
    lockedReason: null,
  }
}

/** Ô hạn nộp đề cương theo cùng quy tắc: bỏ giờ bắt đầu, chỉ xét giờ kết thúc nếu có. */
export function getOutlineSubmissionDeadlineBoxDisplay(
  overview?: OutlineDeadlineInput | null,
): OutlineDeadlineBoxDisplay {
  if (!isOutlineSubmitUnrestricted(overview)) {
    return getOutlineDeadlineBoxDisplay(overview)
  }
  const endText = formatDate(overview?.deadlineEndDate, 'full')
  const rangeText = endText ? `Đến ${endText}` : 'Không giới hạn thời gian'
  const parsedEnd = parseDate(overview?.deadlineEndDate)
  if (!parsedEnd) {
    return { rangeText, countdownLabel: 'Đang mở', badgeClassName: 'bg-blue-50 text-[#1565C0]' }
  }
  const now = Date.now()
  if (now > parsedEnd.getTime()) {
    return { rangeText, countdownLabel: 'Đã hết hạn', badgeClassName: 'bg-rose-50 text-rose-700' }
  }
  const diffMinutes = Math.floor((parsedEnd.getTime() - now) / (1000 * 60))
  return {
    rangeText,
    countdownLabel: `Còn ${formatDurationByHoursMinutes(diffMinutes)}`,
    badgeClassName: 'bg-blue-50 text-[#1565C0]',
  }
}

const OUTLINE_STAGE_ORDER: Record<string, number> = {
  STAGE_1_REGISTERING_ADVISOR: 0,
  STAGE_1_ADVISOR_ASSIGNED: 1,
  STAGE_2_TOPIC_CONFIRMED: 2,
  STAGE_3_OUTLINE_APPROVED: 3,
  STAGE_4_REPORT_APPROVED: 4,
  STAGE_5_REVIEW_PASSED: 5,
  STAGE_6_DEFENSE_COMPLETED: 6,
}

/**
 * Kiểm tra đầy đủ điều kiện mở/khóa thao tác nộp & soạn đề cương theo tài liệu BE (`GET /outline/my-outline`).
 */
export function getOutlineSubmitState(
  outline?: ThesisOutlineResponse | null,
): OutlineSubmitState {
  const deadlineDisplay = getOutlineSubmissionDeadlineDisplay(outline, {
    fallbackName: 'Thời hạn nộp đề cương',
  })

  if (!outline) {
    return {
      canSubmit: false,
      reason: null,
      deadlineDisplay,
    }
  }

  if (!outline.topicPublicId) {
    return {
      canSubmit: false,
      reason: 'Bạn chưa nằm trong danh sách sinh viên thực hiện đồ án của học kỳ này.',
      deadlineDisplay,
    }
  }

  if (outline.topicStatus === 'DISQUALIFIED') {
    const detail = outline.disqualificationReason?.trim()
    return {
      canSubmit: false,
      reason: detail
        ? `Đề tài đã bị đình chỉ (${detail}), không thể nộp đề cương.`
        : 'Đề tài đã bị đình chỉ, không thể nộp đề cương.',
      deadlineDisplay,
    }
  }

  if (outline.topicStatus !== 'IN_PROGRESS') {
    return {
      canSubmit: false,
      reason: `Đề tài hiện ở trạng thái ${outline.topicStatus ?? 'không hợp lệ'}, không thể nộp đề cương.`,
      deadlineDisplay,
    }
  }

  if (outline.status === 'APPROVED') {
    return {
      canSubmit: false,
      reason: 'Đề cương đã được phê duyệt, không thể nộp lại.',
      deadlineDisplay,
    }
  }

  if (outline.status === 'REJECTED') {
    return {
      canSubmit: false,
      reason: 'Đề cương đã bị đánh không đạt, không thể nộp lại.',
      deadlineDisplay,
    }
  }

  if (!outline.lecturerPublicId) {
    return {
      canSubmit: false,
      reason: 'Bạn chưa được phân công giảng viên hướng dẫn.',
      deadlineDisplay,
    }
  }

  const stageRank = OUTLINE_STAGE_ORDER[outline.currentStage ?? ''] ?? -1
  const isTopicConfirmedStage = outline.currentStage === 'STAGE_2_TOPIC_CONFIRMED'
  const hasOfficialTopicTitle = Boolean(outline.topicName?.trim())

  if (!isTopicConfirmedStage) {
    return {
      canSubmit: false,
      reason:
        stageRank < OUTLINE_STAGE_ORDER.STAGE_2_TOPIC_CONFIRMED
          ? null
          : 'Đề tài không ở giai đoạn hợp lệ để nộp đề cương.',
      deadlineDisplay,
    }
  }

  if (!hasOfficialTopicTitle) {
    return {
      canSubmit: false,
      reason: 'Bạn cần chốt tên đề tài chính thức với GVHD trước khi nộp đề cương.',
      deadlineDisplay,
    }
  }

  if (!deadlineDisplay.isOpenForStudent) {
    return {
      canSubmit: false,
      reason: deadlineDisplay.lockedReason,
      deadlineDisplay,
    }
  }

  return {
    canSubmit: true,
    reason: null,
    deadlineDisplay,
  }
}

/** Ánh xạ mã lỗi từ POST /outline/submit sang thông báo hiển thị phù hợp. */
export function getOutlineSubmitErrorMessage(error: unknown): string {
  if (!isApiError(error)) {
    return 'Nộp đề cương thất bại. Vui lòng thử lại.'
  }

  switch (error.code) {
    case OUTLINE_ERROR_CODES.OUTLINE_TOPIC_TITLE_REQUIRED:
      return (
        error.message ||
        'Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương.'
      )
    case OUTLINE_ERROR_CODES.OUTLINE_STAGE_INVALID:
      return (
        error.message ||
        'Đề tài chưa đủ điều kiện hoặc chưa ở giai đoạn nộp đề cương.'
      )
    case OUTLINE_ERROR_CODES.OUTLINE_ALREADY_FINALIZED:
      return error.message || 'Đề cương đã được chốt kết quả, không thể nộp lại.'
    case OUTLINE_ERROR_CODES.OUTLINE_DEADLINE_NOT_FOUND:
      return error.message || 'Học kỳ hiện tại chưa cấu hình thời hạn nộp đề cương.'
    case OUTLINE_ERROR_CODES.OUTLINE_SUBMISSION_DEADLINE_CLOSED:
      return error.message || 'Đã hết thời hạn nộp đề cương.'
    case OUTLINE_ERROR_CODES.TOPIC_NOT_IN_PROGRESS:
      return error.message || 'Đề tài không ở trạng thái đang thực hiện.'
    default:
      return error.message || 'Nộp đề cương thất bại. Vui lòng thử lại.'
  }
}

/** Kiểm tra một response từ BE đã được cấu hình mốc thời hạn hay chưa. */
export function hasConfiguredDeadline(
  overview?: OutlineDeadlineInput | null,
): boolean {
  if (!overview) return false
  return (
    overview.deadlineStatus !== 'NOT_CONFIGURED' ||
    Boolean(overview.deadlineStartDate) ||
    Boolean(overview.deadlineEndDate)
  )
}

/**
 * Kiểm tra xem mốc hạn chốt tên đề tài (`GET /topic/my-title-history`) có khác với
 * mốc hạn nộp đề cương (`GET /outline/my-outline`) hay không để hiển thị đủ 2 hạn trên UI.
 */
export function hasDistinctTopicDeadline(
  topicOverview?: OutlineDeadlineInput | null,
  outlineData?: OutlineDeadlineInput | null,
): boolean {
  if (!hasConfiguredDeadline(topicOverview) || !outlineData) {
    return false
  }
  return (
    topicOverview?.deadlineName !== outlineData.deadlineName ||
    topicOverview?.deadlineStartDate !== outlineData.deadlineStartDate ||
    topicOverview?.deadlineEndDate !== outlineData.deadlineEndDate ||
    topicOverview?.deadlineStatus !== outlineData.deadlineStatus
  )
}
