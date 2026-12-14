import { formatDate, parseDate } from '@/shared/utils'
import type { ReportDeadlineStatus, ThesisFinalReportResponse } from '../types/reports.types'

export interface ReportDeadlineBoxDisplay {
  rangeText: string
  countdownLabel: string
  badgeClassName: string
}

export interface ReportDeadlineDisplay {
  text: string
  badgeText: string | null
  badgeClassName: string
  toneClassName: string
  isOpenForStudent: boolean
  lockedReason: string | null
}

export interface ReportSubmitState {
  canSubmit: boolean
  reason: string | null
  deadlineDisplay: ReportDeadlineDisplay
}

type ReportDeadlineInput = {
  deadlineName?: string | null
  deadlineStartDate?: string | null
  deadlineEndDate?: string | null
  deadlineStatus?: ReportDeadlineStatus | null
}

const REPORT_STAGE_ORDER: Record<string, number> = {
  STAGE_1_REGISTERING_ADVISOR: 0,
  STAGE_1_ADVISOR_ASSIGNED: 1,
  STAGE_2_TOPIC_CONFIRMED: 2,
  STAGE_3_OUTLINE_APPROVED: 3,
  STAGE_4_REPORT_APPROVED: 4,
  STAGE_5_REVIEW_PASSED: 5,
  STAGE_6_DEFENSE_COMPLETED: 6,
}

export function isOutlineApprovedForFinalReport(
  report?: Pick<ThesisFinalReportResponse, 'currentStage'> | null,
): boolean {
  const stageRank = REPORT_STAGE_ORDER[report?.currentStage ?? ''] ?? -1
  return stageRank >= REPORT_STAGE_ORDER.STAGE_3_OUTLINE_APPROVED
}

export function formatReportDeadlineName(
  deadlineName?: string | null,
  fallbackName: string = 'Thời hạn nộp báo cáo Final',
): string {
  const trimmed = deadlineName?.trim()
  return trimmed || fallbackName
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

/** Trạng thái mốc mà khi nộp báo cáo không chặn: chưa tới giờ bắt đầu / chưa thiết lập / để trống giờ bắt đầu. */
const REPORT_SUBMIT_UNRESTRICTED_STATUSES = new Set(['NOT_STARTED', 'NOT_CONFIGURED', 'INACTIVE'])

function isReportSubmitUnrestricted(status?: string | null): boolean {
  return !status || REPORT_SUBMIT_UNRESTRICTED_STATUSES.has(status)
}

/**
 * Định dạng thông tin hạn nộp báo cáo theo UI dạng 1 ô (giống Hạn đăng ký):
 * gồm khoảng ngày giờ (`HH:mm dd/MM/yyyy`) và badge đếm ngược theo ngày/giờ/phút.
 */
export function getReportDeadlineBoxDisplay(
  report?: ReportDeadlineInput | null,
): ReportDeadlineBoxDisplay {
  const startText = formatDate(report?.deadlineStartDate, 'full')
  const endText = formatDate(report?.deadlineEndDate, 'full')
  const rangeText =
    startText && endText
      ? `${startText} – ${endText}`
      : endText
        ? `Đến ${endText}`
        : startText
          ? `Từ ${startText} (chưa có hạn cuối)`
          : 'Chưa thiết lập'

  if (!report) {
    return {
      rangeText: 'Chưa thiết lập',
      countdownLabel: 'Chưa thiết lập',
      badgeClassName: 'bg-slate-100 text-slate-600',
    }
  }

  // Nộp báo cáo không kiểm tra giờ bắt đầu: mốc chưa mở / chưa thiết lập / để trống giờ bắt đầu
  // được coi như đang mở, chỉ xét giờ kết thúc nếu có
  const status = isReportSubmitUnrestricted(report.deadlineStatus) ? 'OPEN' : report.deadlineStatus
  const now = Date.now()
  const parsedStart = parseDate(report.deadlineStartDate)
  const parsedEnd = parseDate(report.deadlineEndDate)

  if (status === 'CLOSED') {
    return {
      rangeText,
      countdownLabel: 'Đã hết hạn',
      badgeClassName: 'bg-rose-50 text-rose-700',
    }
  }

  if (status === 'NOT_STARTED') {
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

  if (status === 'EXTENDED') {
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
      countdownLabel: 'Đã hết hạn',
      badgeClassName: 'bg-rose-50 text-rose-700',
    }
  }

  if (status === 'OPEN') {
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
      rangeText: startText || endText ? rangeText : 'Không giới hạn thời gian',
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
 * Chuyển thông tin mốc thời hạn `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` từ BE
 * sang nhãn hiển thị, badge trạng thái và lý do khóa cho sinh viên.
 */
export function getReportDeadlineDisplay(
  report?: ReportDeadlineInput | null,
): ReportDeadlineDisplay {
  const start = formatDate(report?.deadlineStartDate, 'full')
  const end = formatDate(report?.deadlineEndDate, 'full')

  if (!report) {
    return {
      text: 'Chưa có',
      badgeText: null,
      badgeClassName: 'bg-slate-100 text-slate-600 border-slate-200',
      toneClassName: 'text-slate-500',
      isOpenForStudent: false,
      lockedReason: 'Học kỳ hiện tại chưa cấu hình thời hạn nộp báo cáo Final.',
    }
  }

  // Nộp báo cáo không kiểm tra giờ bắt đầu: mốc chưa mở / chưa thiết lập / để trống giờ bắt đầu
  // được coi như đang mở; có giờ kết thúc mà đã quá thì khóa
  const parsedEnd = parseDate(report.deadlineEndDate)
  const isUnrestricted = isReportSubmitUnrestricted(report.deadlineStatus)
  const status =
    isUnrestricted && parsedEnd && Date.now() > parsedEnd.getTime()
      ? 'CLOSED'
      : isUnrestricted
        ? 'OPEN'
        : report.deadlineStatus

  switch (status) {
    case 'OPEN':
      return {
        text: !start && !end
          ? 'Không giới hạn thời gian'
          : !end
          ? `Từ ${start} (chưa có hạn cuối)`
          : start
            ? `Từ ${start} đến ${end}`
            : `Hạn chót: ${end}`,
        badgeText: 'Đang mở',
        badgeClassName: 'bg-emerald-50 text-emerald-700 border-emerald-200',
        toneClassName: 'text-slate-900',
        isOpenForStudent: true,
        lockedReason: null,
      }
    case 'NOT_STARTED':
      return {
        text: !end ? `Mở từ ${start}` : start ? `Mở từ ${start} – Đóng lúc ${end}` : `Đóng lúc ${end}`,
        badgeText: 'Chưa mở',
        badgeClassName: 'bg-amber-50 text-amber-700 border-amber-200',
        toneClassName: 'text-slate-700',
        isOpenForStudent: false,
        lockedReason: start
          ? `Thời hạn nộp báo cáo chưa mở (mở từ ${start}).`
          : 'Chưa đến thời gian mở nộp báo cáo Final.',
      }
    case 'EXTENDED':
      return {
        text: end || 'Đã hết hạn',
        badgeText: 'Đã hết hạn',
        badgeClassName: 'bg-rose-50 text-rose-700 border-rose-200',
        toneClassName: 'text-rose-700',
        isOpenForStudent: false,
        lockedReason:
          'Đã hết hạn nộp của sinh viên — Đang trong thời gian giảng viên chấm.',
      }
    case 'CLOSED':
    default:
      return {
        text: end || 'Đã hết hạn',
        badgeText: 'Đã hết hạn',
        badgeClassName: 'bg-rose-50 text-rose-700 border-rose-200',
        toneClassName: 'text-rose-700',
        isOpenForStudent: false,
        lockedReason: end
          ? `Thời hạn nộp báo cáo Final đã kết thúc (${end}).`
          : 'Thời hạn nộp báo cáo Final đã kết thúc.',
      }
  }
}

/**
 * Kiểm tra đầy đủ điều kiện mở/khóa nút "Nộp báo cáo Final" theo `API_Student_FinalReport.md`.
 */
export function getFinalReportSubmitState(
  report?: ThesisFinalReportResponse | null,
): ReportSubmitState {
  const deadlineDisplay = getReportDeadlineDisplay(report)

  if (!report) {
    return {
      canSubmit: false,
      reason: null,
      deadlineDisplay,
    }
  }

  if (!report.topicPublicId) {
    return {
      canSubmit: false,
      reason: 'Bạn chưa có đề tài đồ án trong học kỳ này.',
      deadlineDisplay,
    }
  }

  if (report.topicStatus === 'DISQUALIFIED') {
    const detail = report.disqualificationReason?.trim()
    return {
      canSubmit: false,
      reason: detail
        ? `Đề tài đã bị đình chỉ (${detail}), không thể nộp báo cáo Final.`
        : 'Đề tài đã bị đình chỉ, không thể nộp báo cáo Final.',
      deadlineDisplay,
    }
  }

  if (report.topicStatus !== 'IN_PROGRESS') {
    return {
      canSubmit: false,
      reason: `Đề tài hiện ở trạng thái ${report.topicStatus ?? 'không hợp lệ'}, không thể nộp báo cáo Final.`,
      deadlineDisplay,
    }
  }

  if (!isOutlineApprovedForFinalReport(report)) {
    return {
      canSubmit: false,
      reason: 'Đề tài chưa hoàn thành phê duyệt đề cương, chưa thể nộp báo cáo Final.',
      deadlineDisplay,
    }
  }

  if (report.status === 'APPROVED') {
    return {
      canSubmit: false,
      reason: 'Báo cáo Final đã được phê duyệt đạt, không thể nộp lại.',
      deadlineDisplay,
    }
  }

  if (report.status === 'REJECTED') {
    return {
      canSubmit: false,
      reason: 'Báo cáo Final đã có kết quả không đạt, không thể nộp lại.',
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

