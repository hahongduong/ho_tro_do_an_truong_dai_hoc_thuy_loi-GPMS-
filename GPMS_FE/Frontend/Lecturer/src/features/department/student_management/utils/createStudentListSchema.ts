import { z } from 'zod'
import type {
  StudentImportResponse,
  StudentImportRowResult,
  StudentListCreationRequest,
} from '../types'
import { createStudentSchema, EMPTY_CREATE_STUDENT_VALUES } from './createStudentSchema'

/** Số dòng tối đa trong một lần thêm thủ công (nhiều hơn thì nên dùng Import Excel) */
export const MAX_STUDENT_ROWS = 50

// Mỗi dòng dùng lại đúng ràng buộc của form thêm 1 sinh viên, trừ Ngành: BE tự điền ngành Trưởng bộ môn phụ trách.
// serverError: lý do BE trả về cho dòng đó ở lần gửi trước, chỉ để hiển thị, không gửi lên BE
const studentRowSchema = createStudentSchema.omit({ major: true }).extend({
  serverError: z.string().optional(),
})

export const createStudentListSchema = z.object({
  students: z
    .array(studentRowSchema)
    .min(1, 'Cần nhập ít nhất 1 sinh viên')
    .max(MAX_STUDENT_ROWS, `Mỗi lần chỉ thêm tối đa ${MAX_STUDENT_ROWS} sinh viên`),
})

/** Giá trị người dùng nhập trên form (trước khi chuẩn hóa) */
export type CreateStudentListInput = z.input<typeof createStudentListSchema>
/** Dữ liệu sau khi zod chuẩn hóa */
export type CreateStudentListValues = z.output<typeof createStudentListSchema>
export type StudentRowValues = CreateStudentListValues['students'][number]

export const EMPTY_STUDENT_ROW: CreateStudentListInput['students'][number] = {
  studentCode: EMPTY_CREATE_STUDENT_VALUES.studentCode,
  firstName: EMPTY_CREATE_STUDENT_VALUES.firstName,
  lastName: EMPTY_CREATE_STUDENT_VALUES.lastName,
  email: EMPTY_CREATE_STUDENT_VALUES.email,
  phone: EMPTY_CREATE_STUDENT_VALUES.phone,
  batch: EMPTY_CREATE_STUDENT_VALUES.batch,
  className: EMPTY_CREATE_STUDENT_VALUES.className,
}

export const EMPTY_CREATE_STUDENT_LIST_VALUES: CreateStudentListInput = {
  students: [EMPTY_STUDENT_ROW],
}

/** Body POST /student: 7 trường (không có ngành — BE tự điền), bỏ serverError */
export function toCreationRequests(students: StudentRowValues[]): StudentListCreationRequest[] {
  return students.map((student) => ({
    studentCode: student.studentCode,
    firstName: student.firstName,
    lastName: student.lastName,
    email: student.email,
    phone: student.phone,
    batch: student.batch,
    className: student.className,
  }))
}

export interface StudentListSubmitOutcome {
  /** Dòng lỗi giữ lại trên form (đúng dữ liệu vừa gửi) kèm lý do của BE */
  failedRows: StudentRowValues[]
  /** Dòng cảnh báo (đã lưu / không cần thêm) — bỏ khỏi form, báo bằng toast vàng */
  warningRows: StudentImportRowResult[]
  successCount: number
}

/**
 * Ghép kết quả POST /student với các dòng vừa gửi. BE đánh rowNumber = vị trí trong danh sách (bắt đầu từ 1).
 * SUCCESS / WARNING → bỏ khỏi form; ERROR → ở lại form với lý do mới
 */
export function splitStudentListResult(
  submitted: StudentRowValues[],
  response: StudentImportResponse,
): StudentListSubmitOutcome {
  const failedRows: StudentRowValues[] = []
  const warningRows: StudentImportRowResult[] = []
  let successCount = 0

  for (const row of response.rowResults) {
    if (row.status === 'SUCCESS') successCount += 1
    else if (row.status === 'WARNING') warningRows.push(row)
    else {
      const values = submitted[row.rowNumber - 1]
      if (values) failedRows.push({ ...values, serverError: row.message })
    }
  }

  return { failedRows, warningRows, successCount }
}

/** Toast vàng cho các dòng cảnh báo: ít thì liệt kê từng mã SV, nhiều thì chỉ báo số lượng */
export function buildWarningMessage(rows: StudentImportRowResult[]): string | undefined {
  if (rows.length === 0) return undefined
  if (rows.length <= 3) {
    return rows.map((row) => `${row.studentCode ?? `Dòng ${row.rowNumber}`}: ${row.message}`).join('; ')
  }
  return `${rows.length} sinh viên không được thêm mới (đã có trong học kì hoặc đã hoàn thành đồ án)`
}
