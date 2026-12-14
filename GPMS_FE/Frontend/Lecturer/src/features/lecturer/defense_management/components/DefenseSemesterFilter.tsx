import React from 'react'
import { Select } from '@/shared/components/ui'
import type { DefenseSemesterFilter as DefenseSemesterFilterState } from '../hooks/useDefenseSemesterFilter'

interface DefenseSemesterFilterProps {
  filter: DefenseSemesterFilterState
}

/** 2 ô chọn Năm học / Học kỳ, cùng kiểu với màn Duyệt đề cương */
export const DefenseSemesterFilter: React.FC<DefenseSemesterFilterProps> = ({ filter }) => {
  const {
    semesters,
    semestersLoading,
    selectedSemesterId,
    selectedSemester,
    academicYears,
    termsOfYear,
    setSelectedSemesterId,
    handleAcademicYearChange,
  } = filter

  return (
    <div className="flex flex-wrap items-center gap-2.5 shrink-0">
      <Select
        aria-label="Chọn năm học"
        containerClassName="w-auto"
        value={selectedSemester?.academicYear ?? ''}
        onChange={(e) => handleAcademicYearChange(e.target.value)}
        disabled={semestersLoading || academicYears.length === 0}
        className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
      >
        {academicYears.length === 0 ? (
          <option value="">Chưa có năm học</option>
        ) : (
          academicYears.map((year) => (
            <option key={year} value={year}>
              {year.replace('-', '–')}
            </option>
          ))
        )}
      </Select>

      <Select
        aria-label="Chọn học kỳ"
        containerClassName="w-auto"
        value={selectedSemesterId}
        onChange={(e) => setSelectedSemesterId(e.target.value)}
        disabled={semestersLoading || semesters.length === 0}
        className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
      >
        {(selectedSemester?.academicYear ? termsOfYear : semesters).map((sem) => (
          <option key={sem.publicId} value={sem.publicId}>
            {sem.term || sem.name}
          </option>
        ))}
      </Select>
    </div>
  )
}
