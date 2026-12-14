import type { FieldErrors, UseFormRegister } from 'react-hook-form'
import { AlertCircle, Trash2 } from 'lucide-react'
import { Button, FormField, Input } from '@/shared/components/ui'
import type { CreateStudentListInput } from '../utils/createStudentListSchema'
import { STUDENT_EMAIL_DOMAIN } from '../utils/createStudentSchema'

type StudentRowErrors = NonNullable<FieldErrors<CreateStudentListInput>['students']>[number]

interface StudentRowInputsProps {
  index: number
  register: UseFormRegister<CreateStudentListInput>
  errors: StudentRowErrors | undefined
  /** Lý do BE trả về cho dòng này ở lần gửi trước */
  serverError?: string
  /** Chỉ còn 1 dòng thì không cho xóa */
  canRemove: boolean
  onRemove: () => void
  disabled?: boolean
}

/**
 * 1 sinh viên trong popup "Thêm sinh viên" nhiều dòng: 7 ô + nút xóa dòng + lý do lỗi từ BE.
 * Không có ô Ngành: BE tự điền ngành Trưởng bộ môn phụ trách (popup hiển thị chỉ đọc ở trên)
 */
export function StudentRowInputs({
  index,
  register,
  errors,
  serverError,
  canRemove,
  onRemove,
  disabled,
}: StudentRowInputsProps) {
  const name = (field: keyof CreateStudentListInput['students'][number]) =>
    `students.${index}.${field}` as const

  return (
    <div
      className={
        serverError
          ? 'space-y-3 rounded-xl border border-rose-200 bg-rose-50/40 p-4'
          : 'space-y-3 rounded-xl border border-slate-200 bg-white p-4'
      }
    >
      <div className="flex items-center justify-between gap-3">
        <span className="text-[13px] font-semibold text-slate-700">Sinh viên {index + 1}</span>
        <Button
          type="button"
          variant="ghost"
          size="sm"
          disabled={!canRemove || disabled}
          onClick={onRemove}
          aria-label={`Xóa sinh viên ${index + 1}`}
          className="h-8 px-2 text-slate-500 hover:text-[#DC2626]"
        >
          <Trash2 className="h-4 w-4" />
        </Button>
      </div>

      {serverError && (
        <p role="alert" className="flex items-start gap-2 text-[12.5px] font-semibold text-[#DC2626]">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          {serverError}
        </p>
      )}

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <FormField label="Mã sinh viên" required error={errors?.studentCode?.message}>
          <Input placeholder="VD: 2251172489" inputMode="numeric" {...register(name('studentCode'))} />
        </FormField>
        <FormField label="Họ và tên đệm" required error={errors?.firstName?.message}>
          <Input placeholder="VD: Lê Trung" {...register(name('firstName'))} />
        </FormField>
        <FormField label="Tên" required error={errors?.lastName?.message}>
          <Input placeholder="VD: Đức" {...register(name('lastName'))} />
        </FormField>
        <FormField label="Email" required error={errors?.email?.message}>
          <Input
            type="email"
            placeholder={`VD: 2251172489${STUDENT_EMAIL_DOMAIN}`}
            {...register(name('email'))}
          />
        </FormField>
        <FormField label="Số điện thoại" required error={errors?.phone?.message}>
          <Input type="tel" placeholder="VD: 0911111111" {...register(name('phone'))} />
        </FormField>
        <FormField label="Khóa" required error={errors?.batch?.message}>
          <Input placeholder="VD: K63" {...register(name('batch'))} />
        </FormField>
        <FormField label="Lớp" required error={errors?.className?.message}>
          <Input placeholder="VD: 63KTPM1" {...register(name('className'))} />
        </FormField>
      </div>
    </div>
  )
}
