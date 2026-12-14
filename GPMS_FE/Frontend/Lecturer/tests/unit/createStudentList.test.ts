import { describe, expect, it } from 'vitest'
import {
  buildWarningMessage,
  createStudentListSchema,
  MAX_STUDENT_ROWS,
  splitStudentListResult,
  toCreationRequests,
  type StudentRowValues,
} from '@/features/department/student_management/utils/createStudentListSchema'
import type {
  StudentImportResponse,
  StudentImportRowResult,
} from '@/features/department/student_management'

const validRow = {
  studentCode: '2251172489',
  firstName: 'Lê Trung',
  lastName: 'Đức',
  email: '2251172489@gmail.com',
  phone: '0911111111',
  batch: 'K64',
  className: '64KTPM1',
}

const resultRow = (
  rowNumber: number,
  status: StudentImportRowResult['status'],
  message: string,
): StudentImportRowResult => ({
  rowNumber,
  studentCode: `225117248${rowNumber}`,
  firstName: null,
  lastName: null,
  email: null,
  phone: null,
  batch: null,
  className: null,
  majorName: null,
  status,
  message,
})

describe('createStudentListSchema', () => {
  it('danh sách rỗng hoặc quá số dòng tối đa thì báo lỗi', () => {
    expect(createStudentListSchema.safeParse({ students: [] }).success).toBe(false)
    const tooMany = Array.from({ length: MAX_STUDENT_ROWS + 1 }, () => validRow)
    expect(createStudentListSchema.safeParse({ students: tooMany }).success).toBe(false)
  })

  it('lỗi trỏ đúng ô của đúng dòng', () => {
    const result = createStudentListSchema.safeParse({
      students: [validRow, { ...validRow, email: 'abc@' }],
    })
    expect(result.success).toBe(false)
    expect(result.error?.issues[0].path).toEqual(['students', 1, 'email'])
  })

  it('không cần nhập ngành: dòng thiếu ngành vẫn hợp lệ', () => {
    expect(createStudentListSchema.safeParse({ students: [validRow] }).success).toBe(true)
  })

  it('body gửi lên chỉ có 7 trường (không có ngành), bỏ lý do lỗi cũ', () => {
    const [request] = toCreationRequests([{ ...validRow, serverError: 'Email đã tồn tại' }])
    expect(request).toEqual(validRow)
  })
})

describe('splitStudentListResult', () => {
  const submitted: StudentRowValues[] = [
    { ...validRow, studentCode: '2251172481' },
    { ...validRow, studentCode: '2251172482' },
    { ...validRow, studentCode: '2251172483', serverError: 'Lý do cũ' },
  ]
  const response: StudentImportResponse = {
    totalRows: 3,
    successCount: 1,
    warningCount: 1,
    errorCount: 1,
    rowResults: [
      resultRow(1, 'SUCCESS', 'Đã thêm'),
      resultRow(2, 'WARNING', 'Sinh viên đã có trong học kì'),
      resultRow(3, 'ERROR', 'Email đã thuộc về tài khoản khác'),
    ],
  }

  it('dòng lưu được bỏ khỏi form, dòng lỗi ở lại với dữ liệu vừa gửi và lý do mới', () => {
    const outcome = splitStudentListResult(submitted, response)
    expect(outcome.successCount).toBe(1)
    expect(outcome.warningRows.map((row) => row.rowNumber)).toEqual([2])
    expect(outcome.failedRows).toEqual([
      { ...submitted[2], serverError: 'Email đã thuộc về tài khoản khác' },
    ])
  })

  it('toast cảnh báo: ít dòng thì liệt kê mã SV, nhiều dòng thì chỉ báo số lượng', () => {
    expect(buildWarningMessage([])).toBeUndefined()
    expect(buildWarningMessage([resultRow(2, 'WARNING', 'Đã có trong học kì')])).toBe(
      '2251172482: Đã có trong học kì',
    )
    const many = [1, 2, 3, 4].map((n) => resultRow(n, 'WARNING', 'x'))
    expect(buildWarningMessage(many)).toMatch(/^4 sinh viên/)
  })
})
