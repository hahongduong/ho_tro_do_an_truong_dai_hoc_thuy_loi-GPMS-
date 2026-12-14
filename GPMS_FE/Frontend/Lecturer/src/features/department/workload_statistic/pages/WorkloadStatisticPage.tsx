import { useMemo, useState } from 'react'
import { Download, Loader2, Search, ShieldAlert } from 'lucide-react'
import { Button, Input, Select, Skeleton } from '@/shared/components/ui'
import { useMyInfo } from '@/features/auth'
import { useDebounce } from '@/shared/hooks'
import { SemesterScopeFilter, useSemesterScope } from '@/features/department/lecturer_management'
import {
  WorkloadFormulaNote,
  WorkloadSummaryCards,
  WorkloadTable,
  type TeacherWorkload,
  type WorkloadLeadingColumn,
} from '@/features/lecturer'
import { useDepartmentWorkload, useExportDepartmentWorkload } from '../hooks/useDepartmentWorkload'

const TEACHER_COLUMNS: WorkloadLeadingColumn<TeacherWorkload>[] = [
  {
    header: 'Giáo viên',
    className: 'min-w-[220px]',
    render: (t) => (
      <div>
        <div className="font-semibold text-slate-800">{t.fullName}</div>
        <div className="text-[11px] text-slate-500">{t.email}</div>
      </div>
    ),
    // Sắp theo Tên rồi Họ đệm như danh sách tiếng Việt
    sortValue: (t) => {
      const parts = t.fullName.trim().split(/\s+/)
      return [parts.pop(), ...parts].join(' ')
    },
  },
  {
    header: 'Bộ môn',
    render: (t) => (
      <span className="text-slate-700" title={t.departmentName ?? undefined}>
        {t.departmentCode || t.departmentName || '—'}
      </span>
    ),
    sortValue: (t) => t.departmentCode || t.departmentName || '',
  },
]

/**
 * Trưởng bộ môn xem thống kê giờ đồ án của giáo viên: cả khoa, hoặc chỉ phần làm cho sinh viên một ngành.
 */
export default function WorkloadStatisticPage() {
  const { data: user } = useMyInfo()
  const isAuthorized = user?.roles ? user.roles.some((r) => r === 'ADMIN' || r === 'HEAD_OF_MAJOR') : true

  const scope = useSemesterScope({ defaultToCurrent: true, allowAll: false })
  const semesterId = scope.selectedSemesterId && scope.selectedSemesterId !== 'all' ? scope.selectedSemesterId : ''
  const [majorId, setMajorId] = useState('')
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword, 250)

  const { data, isPending, isFetching, isError, error } = useDepartmentWorkload({ semesterId, majorId })
  const exportMutation = useExportDepartmentWorkload()

  const teachers = useMemo(() => {
    const list = data?.teachers ?? []
    const kw = debouncedKeyword.trim().toLowerCase()
    if (!kw) return list
    return list.filter(
      (t) => t.fullName.toLowerCase().includes(kw) || t.email.toLowerCase().includes(kw),
    )
  }, [data?.teachers, debouncedKeyword])

  if (user && !isAuthorized) {
    return (
      <div className="bg-white border border-rose-200 rounded-2xl p-12 text-center shadow-xs max-w-xl mx-auto my-12">
        <ShieldAlert className="w-6 h-6 text-rose-500 mx-auto mb-3" />
        <h3 className="text-base font-bold text-slate-800">Không có quyền truy cập</h3>
        <p className="text-xs text-slate-500 mt-1">Chức năng này chỉ dành cho Trưởng bộ môn hoặc Quản trị viên.</p>
      </div>
    )
  }

  return (
    <div className="space-y-4 w-full">
      <div className="flex flex-wrap items-center gap-3">
        <div className="flex flex-wrap items-center gap-2.5">
          <SemesterScopeFilter
            selectedYear={scope.selectedYear}
            selectedSemesterId={scope.selectedSemesterId}
            academicYears={scope.academicYears}
            termsOfYear={scope.termsOfYear}
            isLoading={scope.isLoading}
            allowAll={false}
            onYearChange={scope.onYearChange}
            onSemesterChange={scope.onSemesterChange}
          />
          <Select
            aria-label="Chọn phạm vi thống kê"
            containerClassName="w-auto"
            value={majorId}
            onChange={(e) => setMajorId(e.target.value)}
            className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
          >
            <option value="">Cả khoa (mọi ngành)</option>
            {(data?.majors ?? []).map((m) => (
              <option key={m.publicId} value={m.publicId}>
                Ngành {m.name || m.code}
              </option>
            ))}
          </Select>
          <Button
            type="button"
            variant="outline"
            disabled={!semesterId || exportMutation.isPending}
            onClick={() => exportMutation.mutate({ semesterId, majorId })}
            className="h-9 rounded-lg border-slate-300 px-4 text-[13px] font-semibold text-slate-700 shadow-none hover:border-slate-400 hover:bg-slate-50 hover:text-slate-700"
          >
            {exportMutation.isPending ? (
              <Loader2 className="animate-spin" />
            ) : (
              <Download />
            )}
            Export file
          </Button>
        </div>
      </div>

      {isError ? (
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          {error instanceof Error ? error.message : 'Không tải được thống kê.'}
        </div>
      ) : (
        <>
          <WorkloadSummaryCards workload={data?.total} />

          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="relative w-full sm:w-72">
              <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-slate-400" />
              <Input
                value={keyword}
                onChange={(e) => setKeyword(e.target.value)}
                placeholder="Tìm theo tên hoặc email giáo viên"
                className="h-9 pl-8 text-[13px]"
              />
            </div>
            <span className="text-xs text-slate-500">
              {isFetching && !isPending ? 'Đang cập nhật... · ' : ''}
              {teachers.length} giáo viên
            </span>
          </div>

          {isPending ? (
            <Skeleton className="h-64 w-full rounded-xl" />
          ) : (
            <WorkloadTable
              rows={teachers}
              getKey={(t) => t.teacherPublicId}
              getWorkload={(t) => t.workload}
              leadingColumns={TEACHER_COLUMNS}
              total={debouncedKeyword.trim() ? undefined : data?.total}
              emptyText={
                debouncedKeyword.trim() ? 'Không có giáo viên phù hợp' : 'Chưa có số liệu trong học kỳ này'
              }
            />
          )}

          <WorkloadFormulaNote coefficients={data?.coefficients} />
        </>
      )}
    </div>
  )
}
