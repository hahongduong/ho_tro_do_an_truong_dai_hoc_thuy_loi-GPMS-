import React, { useState } from 'react'
import { isApiError } from '@/shared/types'
import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
} from '@/shared/components/ui'
import { useAutoCreateDefenseSessions } from '../hooks/useDefenseSchedule'
import {
  buildSessionDrafts,
  councilWindowError,
  distributeEvenly,
  validateSessionDrafts,
} from '../utils/defenseSessions'
import { formatDateSlash, formatTimeSlot, parseIsoParts } from '../utils/defenseDateUtils'
import type { DefenseSessionRequest, DefenseSlot } from '../types'

const MAX_SESSIONS = 20

interface AutoSessionDialogProps {
  councilPublicId: string
  /** Sinh viên đủ điều kiện và chưa gắn ca (có thể đã có giờ cũ), theo đúng thứ tự danh sách */
  students: DefenseSlot[]
  existingSessions: DefenseSessionRequest[]
  councilStartTime: string | null
  councilEndTime: string | null
  defaultDate: string
  onClose: () => void
}

/** Tạo nhiều ca bảo vệ và chia đều sinh viên chưa thuộc ca; xem trước rồi mới lưu trong 1 lần */
export const AutoSessionDialog: React.FC<AutoSessionDialogProps> = ({
  councilPublicId,
  students,
  existingSessions,
  councilStartTime,
  councilEndTime,
  defaultDate,
  onClose,
}) => {
  const mutation = useAutoCreateDefenseSessions(councilPublicId)
  // Gợi ý thêm `count` ca trong khung Hội đồng, tránh giờ và tên của ca đã có và các ca đang soạn
  const suggest = (count: number, kept: DefenseSessionRequest[] = []) =>
    buildSessionDrafts(count, councilStartTime, councilEndTime, defaultDate, [...existingSessions, ...kept])

  const [countText, setCountText] = useState('2')
  // Giữ mọi ca đã soạn: giảm số ca chỉ ẩn bớt, tăng lại thì phần đã chỉnh còn nguyên
  const [savedDrafts, setSavedDrafts] = useState<DefenseSessionRequest[]>(() => suggest(2))
  const [shownCount, setShownCount] = useState(2)
  const drafts = savedDrafts.slice(0, shownCount)
  const [serverError, setServerError] = useState<string | null>(null)

  const count = Number(countText)
  const isCountValid = Number.isInteger(count) && count >= 1 && count <= MAX_SESSIONS
  const groups = distributeEvenly(students, drafts.length)
  // Tạo ca chỉ cần nằm trong khung lịch của Hội đồng (BE cũng chỉ kiểm tra khung này)
  const errors = validateSessionDrafts(drafts, existingSessions).map(
    (error, index) => error || councilWindowError(drafts[index], councilStartTime, councilEndTime),
  )
  const overwrittenCount = students.filter((s) => s.defenseStartTime).length
  const oldTimeLabel = (iso: string) => {
    const parts = parseIsoParts(iso)
    return parts ? `${formatTimeSlot(parts.time)} ${formatDateSlash(parts.date)}` : iso
  }
  const canSubmit = isCountValid && students.length > 0 && errors.every((e) => !e)

  const changeCount = (text: string) => {
    setCountText(text)
    setServerError(null)
    const next = Number(text)
    if (!Number.isInteger(next) || next < 1 || next > MAX_SESSIONS) return
    setShownCount(next)
    setSavedDrafts((current) =>
      next > current.length ? [...current, ...suggest(next - current.length, current)] : current,
    )
  }

  const changeDraft = (index: number, field: keyof DefenseSessionRequest, value: string) => {
    setServerError(null)
    setSavedDrafts((current) => current.map((d, i) => (i === index ? { ...d, [field]: value } : d)))
  }

  const submit = () => {
    if (!canSubmit) return
    mutation.mutate(
      {
        sessions: drafts.map((session, index) => ({
          session: { ...session, name: session.name.trim() },
          defenseAssignmentPublicIds: groups[index].map((s) => s.defenseAssignmentPublicId),
        })),
      },
      {
        onSuccess: onClose,
        onError: (err) =>
          // Giữ nguyên message của BE: có tên ca / sinh viên bị lỗi
          setServerError(isApiError(err) && err.message ? err.message : 'Không tạo được ca bảo vệ'),
      },
    )
  }

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-3xl max-h-[92vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Tạo ca bảo vệ</DialogTitle>
          <DialogDescription className="text-xs text-slate-500">
            Nhập số ca, hệ thống chia đều {students.length} sinh viên đủ điều kiện và chưa thuộc ca nào. Sinh viên
            cùng ca dùng chung giờ của ca; sinh viên đã thuộc ca không bị thay đổi.
          </DialogDescription>
        </DialogHeader>

        {students.length === 0 && (
          <p className="text-xs font-semibold text-amber-800">
            Không có sinh viên nào đủ điều kiện và chưa thuộc ca để chia.
          </p>
        )}

        {overwrittenCount > 0 && (
          <p className="text-xs font-semibold text-amber-800">
            {overwrittenCount} sinh viên đang có giờ nhưng chưa thuộc ca nào: giờ cũ sẽ bị thay bằng giờ của ca và
            sinh viên được thông báo.
          </p>
        )}

        <label className="flex items-center gap-2 text-xs font-bold text-slate-700">
          Số ca
          <Input
            type="number"
            min={1}
            max={MAX_SESSIONS}
            value={countText}
            onChange={(e) => changeCount(e.target.value)}
            className="w-24 text-xs"
          />
        </label>
        {!isCountValid && (
          <p role="alert" className="text-xs font-bold text-[#DC2626]">
            Số ca phải là số nguyên từ 1 đến {MAX_SESSIONS}.
          </p>
        )}

        <div className="space-y-3">
          {drafts.map((draft, index) => (
            <div key={index} className="border border-slate-200 rounded-xl p-3 space-y-2">
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                <Input
                  aria-label={`Tên ca ${index + 1}`}
                  value={draft.name}
                  onChange={(e) => changeDraft(index, 'name', e.target.value)}
                  className="text-xs"
                />
                <Input
                  aria-label={`Ngày ca ${index + 1}`}
                  type="date"
                  value={draft.sessionDate}
                  onChange={(e) => changeDraft(index, 'sessionDate', e.target.value)}
                  className="text-xs"
                />
                <Input
                  aria-label={`Giờ bắt đầu ca ${index + 1}`}
                  type="time"
                  value={draft.startTime}
                  onChange={(e) => changeDraft(index, 'startTime', e.target.value)}
                  className="text-xs"
                />
                <Input
                  aria-label={`Giờ kết thúc ca ${index + 1}`}
                  type="time"
                  value={draft.endTime}
                  onChange={(e) => changeDraft(index, 'endTime', e.target.value)}
                  className="text-xs"
                />
              </div>
              {errors[index] && (
                <p role="alert" className="text-xs font-bold text-[#DC2626]">
                  {errors[index]}
                </p>
              )}
              <details className="text-xs">
                <summary className="cursor-pointer font-bold text-slate-700">
                  Xem trước: {groups[index].length} SV
                </summary>
                <ol className="mt-1.5 list-decimal pl-5 text-slate-600">
                  {groups[index].map((s) => (
                    <li key={s.defenseAssignmentPublicId}>
                      {s.studentName} ({s.studentCode})
                      {s.defenseStartTime && (
                        <span className="text-amber-800"> — ghi đè giờ cũ {oldTimeLabel(s.defenseStartTime)}</span>
                      )}
                    </li>
                  ))}
                </ol>
              </details>
            </div>
          ))}
        </div>

        {serverError && (
          <p role="alert" className="text-sm font-semibold text-[#DC2626]">
            {serverError}
          </p>
        )}

        <DialogFooter>
          <Button type="button" variant="outline" disabled={mutation.isPending} onClick={onClose}>
            Hủy
          </Button>
          <Button type="button" disabled={!canSubmit || mutation.isPending} onClick={submit}>
            {mutation.isPending ? 'Đang tạo...' : `Xác nhận tạo ${drafts.length} ca`}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

export default AutoSessionDialog
