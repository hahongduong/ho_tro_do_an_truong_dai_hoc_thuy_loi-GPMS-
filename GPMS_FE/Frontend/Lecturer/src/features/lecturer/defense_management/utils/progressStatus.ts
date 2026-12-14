import type { CouncilStatus, DefenseSession } from '../types'
import { parseIsoParts } from './defenseDateUtils'

/**
 * Trạng thái tiến độ hiển thị cho Hội đồng / ca bảo vệ:
 * - upcoming: chưa bắt đầu
 * - ongoing: đang diễn ra
 * - awaiting: ca đã hết giờ nhưng Chủ tịch / Thư ký chưa chốt (chỉ dùng cho ca)
 * - completed: đã hoàn thành (Hội đồng hoàn tất / hết lịch; ca đã chốt)
 */
export type ProgressStatus = 'upcoming' | 'ongoing' | 'awaiting' | 'completed'

/** Nhóm lọc 3 trạng thái người dùng nhìn thấy: "chờ chốt" vẫn tính là đang diễn ra */
export type ProgressGroup = 'upcoming' | 'ongoing' | 'completed'

export const progressGroupOf = (status: ProgressStatus): ProgressGroup =>
  status === 'awaiting' ? 'ongoing' : status

/** "YYYY-MM-DDTHH:mm" theo giờ máy (so sánh dạng chuỗi với LocalDateTime của BE, không lệch múi giờ) */
export function toMinuteKey(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

const isoToMinuteKey = (iso: string | null | undefined): string | null => {
  const parts = parseIsoParts(iso)
  return parts ? `${parts.date}T${parts.time}` : null
}

/**
 * Trạng thái Hội đồng: COMPLETED hoặc đã qua giờ kết thúc → đã hoàn thành;
 * chưa có lịch hoặc chưa tới giờ bắt đầu → chưa bắt đầu; còn lại → đang diễn ra.
 */
export function councilProgress(
  council: { status: CouncilStatus; defenseStartTime: string | null; defenseEndTime: string | null },
  now: Date,
): ProgressGroup {
  if (council.status === 'COMPLETED') return 'completed'
  const nowKey = toMinuteKey(now)
  const start = isoToMinuteKey(council.defenseStartTime)
  const end = isoToMinuteKey(council.defenseEndTime)
  if (!start || nowKey < start) return 'upcoming'
  if (end && nowKey >= end) return 'completed'
  return 'ongoing'
}

/** Mốc bắt đầu / kết thúc của ca dạng "YYYY-MM-DDTHH:mm" */
export function sessionWindow(session: Pick<DefenseSession, 'sessionDate' | 'startTime' | 'endTime'>) {
  return {
    start: `${session.sessionDate}T${session.startTime.slice(0, 5)}`,
    end: `${session.sessionDate}T${session.endTime.slice(0, 5)}`,
  }
}

/** Trạng thái ca: đã chốt → hoàn thành; chưa tới giờ → chưa bắt đầu; hết giờ chưa chốt → chờ chốt */
export function sessionProgress(session: DefenseSession, now: Date): ProgressStatus {
  if (session.finalizedAt) return 'completed'
  const nowKey = toMinuteKey(now)
  const { start, end } = sessionWindow(session)
  if (nowKey < start) return 'upcoming'
  if (nowKey >= end) return 'awaiting'
  return 'ongoing'
}

export const PROGRESS_LABEL: Record<ProgressStatus, string> = {
  upcoming: 'Chưa bắt đầu',
  ongoing: 'Đang diễn ra',
  awaiting: 'Chờ chốt ca',
  completed: 'Đã hoàn thành',
}

/** Thứ tự ưu tiên hiển thị: đang diễn ra lên đầu, rồi sắp tới, cuối cùng là đã xong */
export const PROGRESS_ORDER: Record<ProgressStatus, number> = {
  ongoing: 0,
  awaiting: 1,
  upcoming: 2,
  completed: 3,
}
