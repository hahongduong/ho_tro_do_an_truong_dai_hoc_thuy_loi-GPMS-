import React, { useState } from 'react'
import { AlertCircle, Clock, User } from 'lucide-react'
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
  Select,
} from '@/shared/components/ui'
import { useScheduleDefenseSlot, getDefenseScheduleErrorMessage } from '../hooks/useDefenseSchedule'
import type { DefenseSlot } from '../types'
import { formatDateSlash, formatTimeSlot } from '../utils/defenseDateUtils'
import type { DefenseShift } from './DefenseScheduleBoard'

interface ScheduleDefenseSlotDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  councilPublicId: string
  student: DefenseSlot | null
  sessions: DefenseShift[]
  defaultRoom?: string | null
}

/** Sửa lịch 1 sinh viên: chọn ca (giờ lấy theo ca, chỉ đọc), số thứ tự và phòng */
export const ScheduleDefenseSlotDialog: React.FC<ScheduleDefenseSlotDialogProps> = ({
  open,
  onOpenChange,
  councilPublicId,
  student,
  sessions,
  defaultRoom,
}) => (
  <Dialog open={open} onOpenChange={onOpenChange}>
    <DialogContent className="max-w-lg">
      <DialogHeader>
        <DialogTitle className="text-base font-bold text-slate-900 flex items-center gap-2">
          <Clock className="w-5 h-5 text-[#1565C0]" />
          <span>Chỉnh sửa lịch bảo vệ</span>
        </DialogTitle>
        <DialogDescription className="text-xs text-slate-500">
          Giờ bảo vệ lấy theo ca. Thay đổi được thông báo tới sinh viên và các thành viên Hội đồng.
        </DialogDescription>
      </DialogHeader>
      {open && student && (
        <SlotForm
          key={student.defenseAssignmentPublicId}
          councilPublicId={councilPublicId}
          student={student}
          sessions={sessions}
          defaultRoom={defaultRoom}
          onClose={() => onOpenChange(false)}
        />
      )}
    </DialogContent>
  </Dialog>
)

interface SlotFormProps {
  councilPublicId: string
  student: DefenseSlot
  sessions: DefenseShift[]
  defaultRoom?: string | null
  onClose: () => void
}

const SlotForm: React.FC<SlotFormProps> = ({
  councilPublicId,
  student,
  sessions,
  defaultRoom,
  onClose,
}) => {
  const mutation = useScheduleDefenseSlot(councilPublicId)
  const [sessionId, setSessionId] = useState(
    () => sessions.find((s) => s.id === student.sessionPublicId)?.id ?? '',
  )
  const [slotOrder, setSlotOrder] = useState(String(student.slotOrder ?? 1))
  const [room, setRoom] = useState(student.room || defaultRoom || '')
  const [errors, setErrors] = useState<{ session?: string; slotOrder?: string; room?: string; server?: string }>({})

  const session = sessions.find((s) => s.id === sessionId)

  const submit = (event: React.FormEvent) => {
    event.preventDefault()
    const order = Number(slotOrder)
    if (!session) {
      setErrors({ session: 'Vui lòng chọn ca bảo vệ' })
      return
    }
    if (!Number.isInteger(order) || order < 1) {
      setErrors({ slotOrder: 'Số thứ tự phải là số nguyên từ 1 trở lên' })
      return
    }
    setErrors({})
    mutation.mutate(
      {
        defenseAssignmentPublicId: student.defenseAssignmentPublicId,
        data: { slotOrder: order, room: room.trim() || defaultRoom || null, sessionPublicId: session.id },
      },
      {
        onSuccess: onClose,
        onError: (err) => {
          if (isApiError(err) && err.code === 3143) setErrors({ slotOrder: err.message })
          else if (isApiError(err) && err.code === 3145) setErrors({ room: err.message })
          else setErrors({ server: getDefenseScheduleErrorMessage(err) })
        },
      },
    )
  }

  return (
    <form onSubmit={submit} className="space-y-4" noValidate>
      <div className="bg-slate-50 rounded-xl p-3.5 border border-slate-200/80 space-y-1.5 text-xs">
        <div className="flex items-center justify-between gap-2">
          <span className="font-extrabold text-slate-900 text-[13px] flex items-center gap-1.5">
            <User className="w-3.5 h-3.5 text-blue-600" />
            {student.studentName}
          </span>
          <span className="font-mono text-slate-500 font-semibold">MSSV: {student.studentCode}</span>
        </div>
        <div className="text-slate-600 line-clamp-2" title={student.topicName ?? ''}>
          <strong className="text-slate-700">Đề tài:</strong> {student.topicName || 'Chưa có tên đề tài'}
        </div>
      </div>

      {errors.server && (
        <div role="alert" className="p-3 bg-rose-50 border border-rose-200 rounded-xl text-xs text-rose-700 flex items-start gap-2">
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-rose-600" />
          <span>{errors.server}</span>
        </div>
      )}

      <FormField label="Ca bảo vệ" error={errors.session} required>
        <Select aria-label="Ca bảo vệ" value={sessionId} onChange={(e) => setSessionId(e.target.value)}>
          <option value="">{sessions.length === 0 ? 'Chưa có ca nào' : 'Chọn ca'}</option>
          {sessions.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name} · {formatDateSlash(s.date)} {formatTimeSlot(s.startTime)}
            </option>
          ))}
        </Select>
      </FormField>

      {session && (
        <p className="text-xs text-slate-600">
          Giờ bảo vệ: <b>{formatDateSlash(session.date)}</b>, {formatTimeSlot(session.startTime)} –{' '}
          {formatTimeSlot(session.endTime)}
        </p>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
        <FormField label="Số thứ tự (STT)" error={errors.slotOrder} required>
          <Input
            type="number"
            min={1}
            value={slotOrder}
            onChange={(e) => setSlotOrder(e.target.value)}
            className="w-full text-xs"
          />
        </FormField>
        <FormField
          label="Phòng bảo vệ"
          error={errors.room}
          hint="Bỏ trống sẽ lấy địa điểm mặc định của Hội đồng."
        >
          <Input
            type="text"
            value={room}
            onChange={(e) => setRoom(e.target.value)}
            placeholder={defaultRoom ?? ''}
            className="w-full text-xs"
          />
        </FormField>
      </div>

      <DialogFooter className="pt-2">
        <Button type="button" variant="outline" onClick={onClose} disabled={mutation.isPending} className="text-xs">
          Hủy
        </Button>
        <Button type="submit" disabled={mutation.isPending} className="text-xs bg-[#1565C0] hover:bg-[#0D47A1] text-white">
          {mutation.isPending ? 'Đang lưu...' : 'Lưu lịch bảo vệ'}
        </Button>
      </DialogFooter>
    </form>
  )
}
