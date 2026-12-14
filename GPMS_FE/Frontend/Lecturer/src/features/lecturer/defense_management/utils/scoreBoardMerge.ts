import type { DefenseScoreBoard, DefenseScoreEntry } from '../types'

const entryKey = (entry: DefenseScoreEntry) =>
  `${entry.role ?? ''}|${entry.order ?? ''}|${entry.teacherName}`

/**
 * Ghép bản tin realtime vào bảng điểm đang giữ.
 * Bản tin trên kênh chung không biết ai đang xem: không có cờ "mine", và khi `scoreHidden` thì ẩn cả điểm của
 * chính người xem. Giữ lại cờ "mine" và điểm của phiếu mình (chỉ khi phiếu vẫn là đã nộp).
 * `ownScoreKept` = true: điểm đang hiển thị lấy từ dữ liệu cũ → nơi gọi nên tải lại bằng REST.
 */
export function mergeRealtimeBoard(
  incoming: DefenseScoreBoard,
  current: DefenseScoreBoard | undefined,
): { board: DefenseScoreBoard; ownScoreKept: boolean } {
  if (!current) return { board: incoming, ownScoreKept: false }

  let ownScoreKept = false
  const merge = (entry: DefenseScoreEntry, held: DefenseScoreEntry | undefined): DefenseScoreEntry => {
    if (!held?.mine) return entry
    const merged: DefenseScoreEntry = { ...entry, mine: true }
    if (
      incoming.scoreHidden &&
      entry.score == null &&
      entry.status === 'SUBMITTED' &&
      held.status === 'SUBMITTED' &&
      held.score != null
    ) {
      merged.score = held.score
      ownScoreKept = true
    }
    return merged
  }

  const mergeList = (entries: DefenseScoreEntry[], held: DefenseScoreEntry[]) => {
    const heldByKey = new Map(held.map((e) => [entryKey(e), e]))
    return entries.map((e) => merge(e, heldByKey.get(entryKey(e))))
  }

  const mergeSingle = (entry: DefenseScoreEntry | null, held: DefenseScoreEntry | null) =>
    entry ? merge(entry, held && entryKey(held) === entryKey(entry) ? held : undefined) : entry

  const board: DefenseScoreBoard = {
    ...incoming,
    advisor: mergeSingle(incoming.advisor, current.advisor),
    coAdvisor: mergeSingle(incoming.coAdvisor, current.coAdvisor),
    examiners: mergeList(incoming.examiners, current.examiners),
    council: mergeList(incoming.council, current.council),
  }
  return { board, ownScoreKept }
}
