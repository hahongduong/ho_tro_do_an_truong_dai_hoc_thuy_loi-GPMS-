import React, { useMemo, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import type { z } from 'zod'
import { isApiError } from '@/shared/types'
import { formatDate, formatDateForInput } from '@/shared/utils'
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
  Textarea,
} from '@/shared/components/ui'
import { useScheduleExaminerReviewBatch } from '../hooks/useExaminerReview'
import { createScheduleSchema, QUICK_TIME_SLOTS } from '../utils/reviewScheduleForm'
import { canSchedule, scheduleBlockedReason } from '../utils/reviewScheduleGroups'
import type { MyExaminerAssignment } from '../types'

type FormValues = z.infer<ReturnType<typeof createScheduleSchema>>

interface CommonReviewScheduleDialogProps {
  councilPublicId: string
  /** Suất phản biện của giảng viên đang đăng nhập trong Hội đồng đang mở */
  assignments: MyExaminerAssignment[]
  onClose: () => void
}

/** Xếp 1 lịch phản biện chung cho nhiều sinh viên mình phản biện (không đổi lịch của GVPB còn lại) */
export const CommonReviewScheduleDialog: React.FC<CommonReviewScheduleDialogProps> = ({
  councilPublicId,
  assignments,
  onClose,
}) => {
  const mutation = useScheduleExaminerReviewBatch(councilPublicId)

  const sample = assignments.find(canSchedule)
  const minDate = sample?.scheduleStartAt ? formatDateForInput(sample.scheduleStartAt) : undefined
  const maxDate = sample?.scheduleEndAt ? formatDateForInput(sample.scheduleEndAt) : undefined
  const schema = useMemo(() => createScheduleSchema(minDate, maxDate), [minDate, maxDate])

  // Mặc định chọn mọi sinh viên còn xếp được lịch
  const [checkedIds, setCheckedIds] = useState<Set<string>>(
    () => new Set(assignments.filter(canSchedule).map((a) => a.examinerAssignmentPublicId)),
  )
  const selected = assignments.filter((a) => canSchedule(a) && checkedIds.has(a.examinerAssignmentPublicId))
  const overwriteCount = selected.filter((a) => a.reviewDate && a.reviewStartTime).length

  const {
    register,
    handleSubmit,
    setValue,
    setError,
    clearErrors,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      reviewDate: '',
      reviewStartTime: '',
      reviewEndTime: '',
      reviewLocation: '',
      reviewNote: '',
    },
  })

  const toggle = (id: string) => {
    clearErrors('root')
    setCheckedIds((previous) => {
      const next = new Set(previous)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  const onSubmit = (values: FormValues) => {
    if (selected.length === 0) {
      setError('root.server', { message: 'Vui lòng chọn ít nhất 1 sinh viên' })
      return
    }
    mutation.mutate(
      {
        examinerAssignmentPublicIds: selected.map((a) => a.examinerAssignmentPublicId),
        reviewDate: values.reviewDate,
        reviewStartTime: values.reviewStartTime,
        reviewEndTime: values.reviewEndTime,
        reviewLocation: values.reviewLocation,
        reviewNote: values.reviewNote ? values.reviewNote.trim() : null,
      },
      {
        onSuccess: onClose,
        onError: (err) =>
          setError('root.server', {
            message: isApiError(err) && err.message ? err.message : 'Không thể xếp lịch phản biện chung',
          }),
      },
    )
  }

  const submitLabel = mutation.isPending
    ? 'Đang lưu...'
    : `Xếp lịch cho ${selected.length} SV${overwriteCount > 0 ? ` (ghi đè ${overwriteCount} lịch cũ)` : ''}`

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-lg max-h-[92vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Xếp lịch phản biện chung</DialogTitle>
          <DialogDescription className="text-xs text-slate-500">
            Lịch chỉ áp dụng cho suất phản biện của bạn, không thay đổi lịch của GVPB còn lại.
          </DialogDescription>
        </DialogHeader>

        <form noValidate onSubmit={handleSubmit(onSubmit)} className="space-y-4 pt-2">
          <FormField
            label="Ngày phản biện"
            required
            error={errors.reviewDate?.message}
            hint={minDate && maxDate ? `Thời gian cho phép: từ ${minDate} đến ${maxDate}` : undefined}
          >
            <Input type="date" min={minDate} max={maxDate} {...register('reviewDate')} />
          </FormField>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-1.5">
            {QUICK_TIME_SLOTS.map((slot) => (
              <button
                key={slot.label}
                type="button"
                onClick={() => {
                  setValue('reviewStartTime', slot.start, { shouldValidate: true })
                  setValue('reviewEndTime', slot.end, { shouldValidate: true })
                }}
                className="px-2 py-1.5 rounded-lg text-xs font-medium border border-slate-200 bg-slate-50 hover:bg-blue-50 hover:border-blue-300 hover:text-[#1565C0] transition cursor-pointer"
              >
                {slot.label}
              </button>
            ))}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <FormField label="Giờ bắt đầu" required error={errors.reviewStartTime?.message}>
              <Input type="time" {...register('reviewStartTime')} />
            </FormField>
            <FormField label="Giờ kết thúc" required error={errors.reviewEndTime?.message}>
              <Input type="time" {...register('reviewEndTime')} />
            </FormField>
          </div>

          <FormField label="Địa điểm / Phòng phản biện" required error={errors.reviewLocation?.message}>
            <Input placeholder="VD: Phòng 301-A2 hoặc link họp trực tuyến" {...register('reviewLocation')} />
          </FormField>

          <FormField label="Ghi chú thêm (tùy chọn)" error={errors.reviewNote?.message}>
            <Textarea rows={2} placeholder="Nhập ghi chú cho sinh viên..." {...register('reviewNote')} />
          </FormField>

          <fieldset className="space-y-1.5">
            <legend className="text-xs font-semibold text-slate-700">
              Sinh viên ({selected.length}/{assignments.length})
            </legend>
            <div className="border border-slate-200 rounded-xl divide-y divide-slate-100 max-h-56 overflow-y-auto">
              {assignments.map((a) => {
                const reason = scheduleBlockedReason(a)
                return (
                  <label
                    key={a.examinerAssignmentPublicId}
                    className={`flex items-start gap-2 px-3 py-2 text-xs ${reason ? 'text-slate-400' : 'cursor-pointer'}`}
                  >
                    <input
                      type="checkbox"
                      className="mt-0.5"
                      disabled={reason !== null}
                      checked={reason === null && checkedIds.has(a.examinerAssignmentPublicId)}
                      onChange={() => toggle(a.examinerAssignmentPublicId)}
                    />
                    <span className="min-w-0">
                      <span className="font-bold">{a.studentName}</span>{' '}
                      <span className="font-mono">{a.studentCode}</span>
                      {reason ? (
                        <span className="block text-[11px]">{reason}</span>
                      ) : a.reviewDate && a.reviewStartTime ? (
                        <span className="block text-[11px] text-amber-700">
                          Đã có lịch {formatDate(a.reviewDate, 'short')} {a.reviewStartTime}
                        </span>
                      ) : null}
                    </span>
                  </label>
                )
              })}
            </div>
          </fieldset>

          {overwriteCount > 0 && (
            <p className="text-xs font-bold text-amber-700">
              {overwriteCount} sinh viên đã có lịch. Khi lưu, lịch cũ của các sinh viên này sẽ bị ghi đè.
            </p>
          )}

          {errors.root?.server && (
            <p role="alert" className="text-sm font-semibold text-[#DC2626]">
              {errors.root.server.message}
            </p>
          )}

          <DialogFooter className="pt-2">
            <Button type="button" variant="outline" disabled={mutation.isPending} onClick={onClose}>
              Đóng
            </Button>
            <Button type="submit" disabled={mutation.isPending}>
              {submitLabel}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

export default CommonReviewScheduleDialog
