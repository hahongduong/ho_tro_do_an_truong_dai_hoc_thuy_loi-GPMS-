import { useEffect, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { AlertCircle, CalendarClock, Save } from 'lucide-react'
import { Button } from '@/shared/components/ui/button'
import { FormField } from '@/shared/components/ui/form-field'
import { Dialog, DialogContent, DialogTitle } from '@/shared/components/ui/dialog'
import { isApiError } from '@/shared/types'
import { useUpdateCouncilTime } from '../hooks/useDefenseCouncils'
import { toDateInputValue } from '../utils/councilFormatters'
import { editCouncilTimeFormSchema, type DefenseCouncil, type EditCouncilTimeFormValues } from '../types'

interface EditCouncilTimeDialogProps {
  /** null = đóng hộp */
  council: DefenseCouncil | null
  onOpenChange: (open: boolean) => void
}

const inputClass =
  'w-full h-10 px-3 border border-slate-300 rounded-lg text-[13.5px] outline-none focus:border-[#1565C0] focus:ring-[3px] focus:ring-blue-100 transition aria-[invalid=true]:border-[#DC2626]'

/** "2026-01-10T08:00:00" -> "08:00" */
const toTimeInputValue = (iso?: string | null) => (iso ? iso.slice(11, 16) : '')

/** Sửa ngày giờ bảo vệ của 1 hội đồng (nút ở cột Thao tác). BE kiểm tra khung mới nằm trong mốc tổ chức bảo vệ */
export function EditCouncilTimeDialog({ council, onOpenChange }: EditCouncilTimeDialogProps) {
  const mutation = useUpdateCouncilTime()
  // Lỗi BE gắn với hội đồng đang sửa: mở hộp cho hội đồng khác thì không hiện lỗi cũ
  const [error, setError] = useState<{ councilId: string; message: string } | null>(null)
  const serverError = error && council && error.councilId === council.publicId ? error.message : null

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<EditCouncilTimeFormValues>({
    resolver: zodResolver(editCouncilTimeFormSchema),
    defaultValues: { startDate: '', startTime: '', endDate: '', endTime: '' },
  })

  useEffect(() => {
    if (council) {
      reset({
        startDate: toDateInputValue(council.defenseStartTime),
        startTime: toTimeInputValue(council.defenseStartTime) || '08:00',
        endDate: toDateInputValue(council.defenseEndTime),
        endTime: toTimeInputValue(council.defenseEndTime) || '17:00',
      })
    }
  }, [council, reset])

  const onSubmit = handleSubmit((values) => {
    if (!council) return
    setError(null)
    mutation.mutate(
      {
        councilPublicId: council.publicId,
        data: {
          defenseStartTime: `${values.startDate}T${values.startTime}`,
          defenseEndTime: `${values.endDate}T${values.endTime}`,
        },
      },
      {
        onSuccess: () => onOpenChange(false),
        // Giữ nguyên message của BE: có khoảng mốc / ca bảo vệ bị ảnh hưởng
        onError: (err) =>
          setError({
            councilId: council.publicId,
            message: isApiError(err) && err.message ? err.message : 'Không cập nhật được ngày giờ bảo vệ',
          }),
      },
    )
  })

  return (
    <Dialog open={council !== null} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-[540px] p-0 gap-0 overflow-hidden rounded-2xl bg-white border border-slate-200 shadow-2xl">
        <div className="px-6 pt-5 pb-4 border-b border-slate-200 flex items-start gap-3 pr-12">
          <div className="w-10 h-10 rounded-xl bg-[#E3F2FD] text-[#1565C0] flex items-center justify-center shrink-0">
            <CalendarClock className="w-5 h-5" />
          </div>
          <div className="flex-1 min-w-0 text-left">
            <DialogTitle className="text-[16px] font-bold tracking-tight text-slate-800">
              Sửa ngày giờ bảo vệ {council ? `· ${council.name || council.code}` : ''}
            </DialogTitle>
            <p className="text-[12.5px] text-slate-500 mt-0.5">
              Phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ. Đổi ngày thì các ca đã xếp được dời theo.
            </p>
          </div>
        </div>

        <form noValidate onSubmit={onSubmit} className="px-6 py-5 space-y-3.5 text-left">
          {serverError && (
            <div
              role="alert"
              className="p-3 bg-rose-50 border border-rose-200 rounded-xl text-xs text-rose-700 flex items-start gap-2"
            >
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-rose-600" />
              <span>{serverError}</span>
            </div>
          )}
          <div className="grid grid-cols-2 gap-3.5">
            <FormField label="Từ ngày" required error={errors.startDate?.message}>
              <input type="date" aria-label="Từ ngày" className={inputClass} {...register('startDate')} />
            </FormField>
            <FormField label="Giờ bắt đầu" required error={errors.startTime?.message}>
              <input type="time" aria-label="Giờ bắt đầu" className={inputClass} {...register('startTime')} />
            </FormField>
            <FormField label="Đến ngày" required error={errors.endDate?.message}>
              <input type="date" aria-label="Đến ngày" className={inputClass} {...register('endDate')} />
            </FormField>
            <FormField label="Giờ kết thúc" required error={errors.endTime?.message}>
              <input type="time" aria-label="Giờ kết thúc" className={inputClass} {...register('endTime')} />
            </FormField>
          </div>
        </form>

        <div className="px-6 py-3.5 border-t border-slate-200 bg-slate-50/70 flex items-center justify-end gap-2">
          <Button
            type="button"
            variant="outline"
            onClick={() => onOpenChange(false)}
            disabled={mutation.isPending}
            className="h-9 px-4 rounded-lg bg-white border border-slate-300 text-slate-700 text-[13px] font-semibold hover:bg-slate-50"
          >
            Hủy
          </Button>
          <Button
            type="button"
            onClick={onSubmit}
            disabled={mutation.isPending}
            className="h-9 px-4 rounded-lg bg-[#1565C0] text-white text-[13px] font-semibold hover:bg-[#0D47A1] shadow-sm inline-flex items-center gap-1.5"
          >
            <Save className="w-4 h-4" />
            <span>{mutation.isPending ? 'Đang lưu...' : 'Lưu'}</span>
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  )
}
