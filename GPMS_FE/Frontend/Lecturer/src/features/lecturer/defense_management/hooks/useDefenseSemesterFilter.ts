import { useMemo } from 'react'
import { useSearchParams } from 'react-router-dom'
import {
  useLecturerCurrentSemester,
  useLecturerSemesters,
} from '@/features/lecturer/supervisor_registration'

const SEMESTER_PARAM = 'semesterId'

/**
 * Bộ lọc Năm học / Học kỳ cho màn "Lịch bảo vệ & phản biện" và "Hội đồng bảo vệ".
 * Học kỳ đang chọn lưu trên URL (?semesterId=) để quay lại trang vẫn giữ lựa chọn;
 * chưa chọn thì lấy học kỳ hiện tại, không có học kỳ hiện tại thì lấy học kỳ đầu danh sách.
 */
export function useDefenseSemesterFilter() {
  const [searchParams, setSearchParams] = useSearchParams()
  const semestersQuery = useLecturerSemesters()
  const currentSemesterQuery = useLecturerCurrentSemester()

  const semesters = useMemo(() => semestersQuery.data ?? [], [semestersQuery.data])
  const storedSemesterId = searchParams.get(SEMESTER_PARAM) ?? ''

  const selectedSemesterId =
    storedSemesterId ||
    currentSemesterQuery.data?.publicId ||
    (currentSemesterQuery.isPending ? '' : (semesters[0]?.publicId ?? ''))

  const selectedSemester =
    semesters.find((s) => s.publicId === selectedSemesterId) ?? currentSemesterQuery.data

  const academicYears = useMemo(
    () => [...new Set(semesters.map((s) => s.academicYear).filter(Boolean))],
    [semesters],
  )

  const termsOfYear = useMemo(
    () => semesters.filter((s) => s.academicYear === selectedSemester?.academicYear),
    [semesters, selectedSemester?.academicYear],
  )

  const setSelectedSemesterId = (semesterId: string) => {
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev)
        if (semesterId) next.set(SEMESTER_PARAM, semesterId)
        else next.delete(SEMESTER_PARAM)
        return next
      },
      { replace: true },
    )
  }

  // Đổi năm học: chọn học kỳ đầu tiên của năm đó
  const handleAcademicYearChange = (academicYear: string) => {
    const firstOfYear = semesters.find((s) => s.academicYear === academicYear)
    if (firstOfYear) setSelectedSemesterId(firstOfYear.publicId)
  }

  return {
    semesters,
    // Chờ xác định học kỳ xong mới gọi API danh sách, tránh tải lần đầu toàn bộ học kỳ
    semestersLoading: semestersQuery.isPending || currentSemesterQuery.isPending,
    selectedSemesterId,
    selectedSemester,
    academicYears,
    termsOfYear,
    setSelectedSemesterId,
    handleAcademicYearChange,
  }
}

export type DefenseSemesterFilter = ReturnType<typeof useDefenseSemesterFilter>
