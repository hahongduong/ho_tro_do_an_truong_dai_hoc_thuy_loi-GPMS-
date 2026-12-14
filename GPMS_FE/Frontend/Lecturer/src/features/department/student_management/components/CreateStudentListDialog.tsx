import { useEffect } from 'react'
import { useFieldArray, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { AlertCircle, GraduationCap, Loader2, Plus, UserPlus } from 'lucide-react'
import { toast } from '@/shared/components/feedback/toast.store'
import { Button, Dialog, DialogContent } from '@/shared/components/ui'
import { useCreateStudents, useMyMajor } from '../hooks/useStudents'
import type { SemesterOption } from '../types'
import {
  buildWarningMessage,
  createStudentListSchema,
  EMPTY_CREATE_STUDENT_LIST_VALUES,
  EMPTY_STUDENT_ROW,
  MAX_STUDENT_ROWS,
  splitStudentListResult,
  toCreationRequests,
  type CreateStudentListInput,
  type CreateStudentListValues,
} from '../utils/createStudentListSchema'
import { StudentRowInputs } from './StudentRowInputs'
import { TargetSemesterNote } from './TargetSemesterNote'

interface CreateStudentListDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Học kì hiện tại — chỉ để hiển thị, không gửi lên BE */
  targetSemester?: SemesterOption
}

/**
 * Popup "Thêm sinh viên" của Trưởng bộ môn: nhập nhiều sinh viên rồi gửi một lần (POST /student).
 * BE lưu một phần: dòng lưu được bị bỏ khỏi form, dòng lỗi ở lại kèm lý do để sửa rồi gửi lại cả loạt.
 * Không chọn ngành: BE tự điền ngành Trưởng bộ môn phụ trách, popup chỉ hiển thị (GET /student/my-major).
 * Admin vẫn dùng CreateStudentDialog (1 sinh viên, có chọn ngành, POST /student/account)
 */
export function CreateStudentListDialog({
  open,
  onOpenChange,
  targetSemester,
}: CreateStudentListDialogProps) {
  const createStudents = useCreateStudents()
  const myMajor = useMyMajor({ enabled: open })

  const {
    control,
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<CreateStudentListInput, unknown, CreateStudentListValues>({
    resolver: zodResolver(createStudentListSchema),
    defaultValues: EMPTY_CREATE_STUDENT_LIST_VALUES,
  })
  const { fields, append, remove, replace } = useFieldArray({ control, name: 'students' })

  // Mỗi lần mở popup: làm trống form, còn 1 dòng
  useEffect(() => {
    if (open) reset(EMPTY_CREATE_STUDENT_LIST_VALUES)
  }, [open, reset])

  // Đang lưu thì không cho đóng, tránh tưởng đã hủy trong khi BE vẫn ghi
  const handleOpenChange = (value: boolean) => {
    if (!value && createStudents.isPending) return
    onOpenChange(value)
  }

  const onSubmit = (values: CreateStudentListValues) => {
    createStudents.mutate(toCreationRequests(values.students), {
      onSuccess: (response) => {
        const { failedRows, warningRows, successCount } = splitStudentListResult(
          values.students,
          response,
        )
        if (successCount > 0) toast.success(`Đã thêm ${successCount} sinh viên vào học kì`)
        const warningMessage = buildWarningMessage(warningRows)
        if (warningMessage) toast.warning(warningMessage, 5000)

        if (failedRows.length === 0) {
          onOpenChange(false)
          return
        }
        // Chỉ giữ dòng lỗi (đúng dữ liệu vừa gửi + lý do của BE) để sửa rồi gửi lại
        replace(failedRows)
      },
      // Lỗi chung của cả danh sách: 3030 (chưa có kì hiện tại), 3023 (kì đã kết thúc), 4000, mất mạng.
      // Không dòng nào được lưu → giữ nguyên form
      onError: (error) => setError('root.server', { message: error.message }),
    })
  }

  const listError = errors.students?.root?.message ?? errors.students?.message
  const serverError = errors.root?.server?.message

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogContent className="max-h-[92vh] max-w-5xl gap-0 overflow-hidden p-0 rounded-2xl flex flex-col shadow-2xl">
        {/* Header */}
        <div className="flex items-start gap-3.5 border-b border-slate-200 bg-white px-6 py-4.5 pr-12">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#E3F2FD] text-[#1565C0] shadow-sm shadow-[#1565C0]/10">
            <UserPlus className="h-5 w-5" />
          </div>
          <div className="flex-1 min-w-0">
            <h3 className="text-[16px] font-bold text-slate-800 tracking-tight">Thêm sinh viên</h3>
            <p className="text-[12.5px] text-slate-500 mt-0.5">
              Nhập một hoặc nhiều sinh viên làm đồ án tốt nghiệp trong học kỳ này (tối đa{' '}
              {MAX_STUDENT_ROWS} sinh viên mỗi lần)
            </p>
          </div>
        </div>

        {/* noValidate: tắt popup mặc định của trình duyệt, hiển thị lỗi qua zod + FormField */}
        <form noValidate onSubmit={handleSubmit(onSubmit)} className="flex flex-col flex-1 overflow-hidden">
          <div className="overflow-y-auto px-6 py-5 space-y-4 flex-1 bg-slate-50/60 [scrollbar-width:thin]">
            <TargetSemesterNote label="Thêm vào" semester={targetSemester} />
            <MajorNote
              name={myMajor.data?.name}
              loading={myMajor.isPending}
              errorMessage={myMajor.error?.message}
            />

            {serverError && (
              <div
                role="alert"
                className="flex items-start gap-2.5 rounded-xl border border-rose-200 bg-rose-50/90 p-3.5 text-[12.5px] text-rose-700"
              >
                <AlertCircle className="h-4.5 w-4.5 shrink-0 text-rose-600 mt-0.5" />
                <div className="flex-1 font-medium leading-relaxed">{serverError}</div>
              </div>
            )}

            {fields.map((field, index) => (
              <StudentRowInputs
                key={field.id}
                index={index}
                register={register}
                errors={errors.students?.[index]}
                serverError={field.serverError}
                canRemove={fields.length > 1}
                onRemove={() => remove(index)}
                disabled={createStudents.isPending}
              />
            ))}

            {listError && (
              <p role="alert" className="text-xs font-semibold text-[#DC2626]">
                {listError}
              </p>
            )}

            <Button
              type="button"
              variant="outline"
              disabled={fields.length >= MAX_STUDENT_ROWS || createStudents.isPending}
              onClick={() => append(EMPTY_STUDENT_ROW)}
              className="w-full h-10 border-dashed border-slate-300 text-[13px] font-semibold text-[#1565C0] cursor-pointer"
            >
              <Plus className="h-4 w-4" />
              Thêm dòng
            </Button>
          </div>

          {/* Footer */}
          <div className="flex items-center justify-end gap-3 border-t border-slate-200 bg-slate-50/80 px-6 py-3.5">
            <Button
              type="button"
              variant="outline"
              disabled={createStudents.isPending}
              onClick={() => handleOpenChange(false)}
              className="h-9 px-4.5 rounded-lg border border-slate-300 bg-white text-[13px] font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
            >
              Hủy
            </Button>
            <Button
              type="submit"
              disabled={createStudents.isPending}
              className="h-9 px-5 rounded-lg bg-[#1565C0] hover:bg-[#0D47A1] text-white text-[13px] font-semibold shadow-sm shadow-[#1565C0]/25 inline-flex items-center gap-2 cursor-pointer"
            >
              {createStudents.isPending ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>Đang lưu...</span>
                </>
              ) : (
                <>
                  <UserPlus className="h-4 w-4" />
                  <span>Thêm {fields.length} sinh viên</span>
                </>
              )}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  )
}

interface MajorNoteProps {
  name: string | undefined
  loading: boolean
  errorMessage: string | undefined
}

/** Dòng "Ngành: Kỹ thuật phần mềm" chỉ đọc — mọi sinh viên thêm vào đều thuộc ngành này */
function MajorNote({ name, loading, errorMessage }: MajorNoteProps) {
  if (errorMessage) {
    return (
      <p role="alert" className="flex items-center gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-700">
        <GraduationCap className="h-4 w-4 shrink-0" />
        Không lấy được ngành phụ trách: {errorMessage}
      </p>
    )
  }
  return (
    <p className="flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-600">
      <GraduationCap className="h-4 w-4 shrink-0 text-blue-600" />
      Ngành:{' '}
      <span className="font-semibold text-slate-900">{loading ? 'Đang tải...' : name}</span>
    </p>
  )
}
