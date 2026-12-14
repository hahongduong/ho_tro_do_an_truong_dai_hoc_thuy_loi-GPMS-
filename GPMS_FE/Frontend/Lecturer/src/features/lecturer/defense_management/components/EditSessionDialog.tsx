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
  FormField,
  Input,
} from '@/shared/components/ui'
import { useUpdateDefenseSession } from '../hooks/useDefenseSchedule'
import { councilWindowError, validateSessionDrafts } from '../utils/defenseSessions'
import type { DefenseSessionRequest } from '../types'

interface EditSessionDialogProps {
  councilPublicId: string
  sessionPublicId: string
  initial: DefenseSessionRequest
  /** Các ca khác của Hội đồng, để báo trùng tên / chồng giờ ngay trên form */
  otherSessions: DefenseSessionRequest[]
  /** Khung lịch bảo vệ của Hội đồng: ca phải nằm trọn trong khung này */
  councilStartTime: string | null
  councilEndTime: string | null
  studentCount: number
  onClose: () => void
}

/** Sửa tên, ngày giờ ca; giờ bảo vệ của sinh viên trong ca đổi theo */
export const EditSessionDialog: React.FC<EditSessionDialogProps> = ({
  councilPublicId,
  sessionPublicId,
  initial,
  otherSessions,
  councilStartTime,
  councilEndTime,
  studentCount,
  onClose,
}) => {
  const mutation = useUpdateDefenseSession(councilPublicId)
  // Chỉ lấy giá trị lúc mở hộp: dữ liệu tải lại ngầm không được ghi đè phần đang nhập
  const [original] = useState(initial)
  const [draft, setDraft] = useState(initial)
  const [serverError, setServerError] = useState<string | null>(null)

  const isTimeChanged =
    draft.sessionDate !== original.sessionDate ||
    draft.startTime !== original.startTime ||
    draft.endTime !== original.endTime
  // Chỉ đổi tên thì BE không kiểm tra lại khung giờ, nên form cũng chỉ check khung khi đổi ngày giờ
  const error =
    validateSessionDrafts([draft], otherSessions)[0] ||
    (isTimeChanged ? councilWindowError(draft, councilStartTime, councilEndTime) : '')
  const isChanged = isTimeChanged || draft.name.trim() !== original.name

  const change = (field: keyof DefenseSessionRequest, value: string) => {
    setServerError(null)
    setDraft((current) => ({ ...current, [field]: value }))
  }

  const submit = () => {
    if (error || !isChanged) return
    mutation.mutate(
      { sessionPublicId, data: { session: { ...draft, name: draft.name.trim() }, original } },
      {
        onSuccess: onClose,
        onError: (err) =>
          // Giữ nguyên message của BE: có tên ca / sinh viên bị chồng giờ
          setServerError(isApiError(err) && err.message ? err.message : 'Không cập nhật được ca bảo vệ'),
      },
    )
  }

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>Sửa ca bảo vệ</DialogTitle>
          <DialogDescription className="text-xs text-slate-500">
            Ca đang có {studentCount} sinh viên. Sinh viên cùng ca dùng chung giờ của ca.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-3.5">
          <FormField label="Tên ca bảo vệ" required>
            <Input
              aria-label="Tên ca bảo vệ"
              value={draft.name}
              onChange={(e) => change('name', e.target.value)}
              className="text-xs"
            />
          </FormField>
          <FormField label="Ngày diễn ra" required>
            <Input
              aria-label="Ngày diễn ra"
              type="date"
              value={draft.sessionDate}
              onChange={(e) => change('sessionDate', e.target.value)}
              className="text-xs"
            />
          </FormField>
          <div className="grid grid-cols-2 gap-3">
            <FormField label="Giờ bắt đầu" required>
              <Input
                aria-label="Giờ bắt đầu"
                type="time"
                value={draft.startTime}
                onChange={(e) => change('startTime', e.target.value)}
                className="text-xs"
              />
            </FormField>
            <FormField label="Giờ kết thúc" required>
              <Input
                aria-label="Giờ kết thúc"
                type="time"
                value={draft.endTime}
                onChange={(e) => change('endTime', e.target.value)}
                className="text-xs"
              />
            </FormField>
          </div>
        </div>

        {isTimeChanged && studentCount > 0 && (
          <p className="text-xs font-semibold text-amber-800">
            Giờ bảo vệ của {studentCount} sinh viên trong ca sẽ đổi theo; sinh viên và thành viên Hội đồng được
            thông báo.
          </p>
        )}
        {(error || serverError) && (
          <p role="alert" className="text-xs font-bold text-[#DC2626]">
            {error || serverError}
          </p>
        )}

        <DialogFooter>
          <Button type="button" variant="outline" disabled={mutation.isPending} onClick={onClose}>
            Hủy
          </Button>
          <Button type="button" disabled={Boolean(error) || !isChanged || mutation.isPending} onClick={submit}>
            {mutation.isPending ? 'Đang lưu...' : 'Lưu thay đổi'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

export default EditSessionDialog
