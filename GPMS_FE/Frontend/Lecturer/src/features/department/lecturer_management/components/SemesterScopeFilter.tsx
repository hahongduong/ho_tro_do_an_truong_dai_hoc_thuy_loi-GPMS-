import { Select } from '@/shared/components/ui'
import type { SemesterOption } from '@/features/department/student_management'

// Đồng bộ với StudentManagementPage & ScheduleManagementPage (cao 36px, chữ 13px đậm)
const SCOPE_SELECT_CLASS =
  'h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none'

interface SemesterScopeFilterProps {
  selectedYear: string
  selectedSemesterId: string
  academicYears: string[]
  termsOfYear: SemesterOption[]
  isLoading?: boolean
  allowAll?: boolean
  yearAriaLabel?: string
  semesterAriaLabel?: string
  onYearChange: (year: string) => void
  onSemesterChange: (semesterId: string) => void
}

export function SemesterScopeFilter({
  selectedYear,
  selectedSemesterId,
  academicYears,
  termsOfYear,
  isLoading,
  allowAll = false,
  yearAriaLabel = 'Chọn năm học',
  semesterAriaLabel = 'Chọn học kỳ',
  onYearChange,
  onSemesterChange,
}: SemesterScopeFilterProps) {
  return (
    <div className="flex items-center gap-2.5 flex-wrap">
      <Select
        value={selectedYear}
        onChange={(e) => onYearChange(e.target.value)}
        disabled={!allowAll && academicYears.length === 0}
        aria-label={yearAriaLabel}
        className={SCOPE_SELECT_CLASS}
        containerClassName="w-auto"
      >
        {allowAll ? (
          <option value="all">
            {isLoading ? 'Đang tải năm học...' : 'Tất cả năm học'}
          </option>
        ) : (
          academicYears.length === 0 && (
            <option value="">
              {isLoading ? 'Đang tải...' : 'Chưa có năm học'}
            </option>
          )
        )}
        {academicYears.map((year) => (
          <option key={year} value={year}>
            {year.replace('-', '–')}
          </option>
        ))}
      </Select>

      <Select
        value={selectedSemesterId}
        onChange={(e) => onSemesterChange(e.target.value)}
        disabled={!allowAll && termsOfYear.length === 0}
        aria-label={semesterAriaLabel}
        className={SCOPE_SELECT_CLASS}
        containerClassName="w-auto"
      >
        {allowAll ? (
          <option value="all">
            {isLoading ? 'Đang tải học kỳ...' : 'Tất cả học kỳ'}
          </option>
        ) : (
          termsOfYear.length === 0 && (
            <option value="">
              {isLoading ? 'Đang tải...' : 'Chưa có học kỳ'}
            </option>
          )
        )}
        {termsOfYear.map((s) => (
          <option key={s.publicId} value={s.publicId}>
            {s.term || s.name}
          </option>
        ))}
      </Select>
    </div>
  )
}

