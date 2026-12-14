import type { DefenseSessionRequest } from '../types'
import { formatDateSlash, parseIsoParts } from './defenseDateUtils'

/** Chia danh sách thành `count` nhóm theo đúng thứ tự, số lượng chênh nhau tối đa 1 (10 -> 4-3-3) */
export function distributeEvenly<T>(items: T[], count: number): T[][] {
  const base = Math.floor(items.length / count)
  const extra = items.length % count
  let start = 0
  return Array.from({ length: count }, (_, index) => {
    const size = base + (index < extra ? 1 : 0)
    const group = items.slice(start, start + size)
    start += size
    return group
  })
}

/** Hai ca mỗi ngày: sáng rồi chiều */
const DAILY_SLOTS = [
  { startTime: '07:00', endTime: '11:00' },
  { startTime: '13:00', endTime: '17:00' },
]

const nextDate = (date: string): string => {
  const next = new Date(`${date}T00:00:00Z`)
  next.setUTCDate(next.getUTCDate() + 1)
  return next.toISOString().slice(0, 10)
}

/** "YYYY-MM-DDTHH:mm" để so sánh theo chuỗi; null nếu Hội đồng chưa có mốc này */
const toMinuteKey = (iso: string | null): string | null => {
  const parts = parseIsoParts(iso)
  return parts ? `${parts.date}T${parts.time}` : null
}

const isSlotTaken = (slot: DefenseSessionRequest, existing: DefenseSessionRequest[]): boolean =>
  existing.some(
    (o) => o.sessionDate === slot.sessionDate && slot.startTime < o.endTime && o.startTime < slot.endTime,
  )

/**
 * Gợi ý N ca lần lượt: 07:00 – 11:00, 13:00 – 17:00, rồi sang ngày kế tiếp (không bỏ cuối tuần),
 * bắt đầu từ ngày đầu của Hội đồng. Bỏ qua buổi đã có ca; buổi lấn ra ngoài khung Hội đồng thì co lại
 * cho vừa. Tên "Ca k" không trùng ca đã có.
 */
export function buildSessionDrafts(
  count: number,
  councilStart: string | null,
  councilEnd: string | null,
  fallbackDate: string,
  existing: DefenseSessionRequest[],
): DefenseSessionRequest[] {
  const from = toMinuteKey(councilStart)
  const to = toMinuteKey(councilEnd)
  let date = from?.slice(0, 10) ?? fallbackDate
  if (!date) return []

  const taken = new Set(existing.map((s) => s.name.trim().toLowerCase()))
  let number = 1
  const drafts: DefenseSessionRequest[] = []
  while (drafts.length < count) {
    for (const slot of DAILY_SLOTS) {
      if (drafts.length >= count) break
      let { startTime, endTime } = slot
      // Buổi đã qua trước giờ Hội đồng bắt đầu thì bỏ
      if (from && `${date}T${endTime}` <= from) continue
      if (from && `${date}T${startTime}` < from) startTime = from.slice(11)
      // Hết khung Hội đồng thì vẫn gợi ý đúng nhịp; form báo ngoài khung để người dùng tự chỉnh
      if (to && `${date}T${startTime}` < to && `${date}T${endTime}` > to) endTime = to.slice(11)
      const candidate = { name: '', sessionDate: date, startTime, endTime }
      if (isSlotTaken(candidate, existing)) continue
      while (taken.has(`ca ${number}`)) number++
      drafts.push({ ...candidate, name: `Ca ${number++}` })
    }
    date = nextDate(date)
  }
  return drafts
}

/** Lỗi của ca nằm ngoài khung lịch Hội đồng; '' = nằm trong khung hoặc Hội đồng chưa có khung */
export function councilWindowError(draft: DefenseSessionRequest, start: string | null, end: string | null): string {
  const from = toMinuteKey(start)
  const to = toMinuteKey(end)
  const isOutside =
    (from !== null && `${draft.sessionDate}T${draft.startTime}` < from) ||
    (to !== null && `${draft.sessionDate}T${draft.endTime}` > to)
  if (!isOutside) return ''
  const label = (key: string | null) => (key ? `${key.slice(11)} ${formatDateSlash(key.slice(0, 10))}` : '…')
  return `Ngoài khung giờ của Hội đồng (${label(from)} – ${label(to)})`
}

/** Lỗi của từng ca sắp tạo (khớp quy tắc BE: tên không trùng, giờ hợp lệ, không chồng giờ); '' = hợp lệ */
export function validateSessionDrafts(
  drafts: DefenseSessionRequest[],
  existing: DefenseSessionRequest[],
): string[] {
  return drafts.map((draft, index) => {
    const name = draft.name.trim()
    if (!name || !draft.sessionDate || !draft.startTime || !draft.endTime) {
      return 'Vui lòng nhập đủ tên, ngày và giờ'
    }
    if (draft.startTime >= draft.endTime) return 'Giờ bắt đầu phải trước giờ kết thúc'
    const others = [...existing, ...drafts.slice(0, index)]
    if (others.some((o) => o.name.trim().toLowerCase() === name.toLowerCase())) {
      return 'Tên ca đã tồn tại'
    }
    const clash = others.find(
      (o) =>
        o.sessionDate === draft.sessionDate &&
        draft.startTime < o.endTime &&
        o.startTime < draft.endTime,
    )
    return clash ? `Chồng giờ với "${clash.name}" (${clash.startTime} – ${clash.endTime})` : ''
  })
}
