export type SemesterCode = 'HK1' | 'HK2'

export interface StudentTerm {
  year: string
  semester: SemesterCode
}

export interface SemesterSelectItem {
  value: SemesterCode
  label: string
}

export interface SemesterOption {
  id: string
  label: string
}

export const TERM_STORAGE_KEY = 'student_term_filter_v1'

export const ACADEMIC_YEARS = ['2026-2027', '2025-2026', '2024-2025'] as const

export const ACADEMIC_SEMESTERS: readonly SemesterSelectItem[] = [
  { value: 'HK1', label: 'Học kỳ 1' },
  { value: 'HK2', label: 'Học kỳ 2' },
]

export const DEFAULT_TERM: StudentTerm = {
  year: '2026-2027',
  semester: 'HK2',
}

export const DEFAULT_SEMESTERS: SemesterOption[] = [
  { id: '2026-2027|HK2', label: '2026-2027 · Học kỳ 2' },
  { id: '2026-2027|HK1', label: '2026-2027 · Học kỳ 1' },
  { id: '2025-2026|HK2', label: '2025-2026 · Học kỳ 2' },
]

export function loadSavedTerm(): StudentTerm {
  try {
    const raw = localStorage.getItem(TERM_STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<StudentTerm> | null
      if (
        parsed &&
        typeof parsed.year === 'string' &&
        (ACADEMIC_YEARS as readonly string[]).includes(parsed.year) &&
        (parsed.semester === 'HK1' || parsed.semester === 'HK2')
      ) {
        return { year: parsed.year, semester: parsed.semester }
      }
    }
  } catch {
    // ignore storage errors
  }
  return DEFAULT_TERM
}

export function saveTermToStorage(term: StudentTerm): void {
  try {
    localStorage.setItem(TERM_STORAGE_KEY, JSON.stringify(term))
  } catch {
    // ignore storage errors
  }
}

export function getTermLabel(term: StudentTerm): string {
  const sem = ACADEMIC_SEMESTERS.find((item) => item.value === term.semester)
  return `${sem ? sem.label : term.semester} - Năm học ${term.year}`
}
