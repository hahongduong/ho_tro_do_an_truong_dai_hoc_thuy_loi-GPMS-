import { Skeleton } from '@/shared/components/ui'
import { DefenseSemesterFilter, useDefenseSemesterFilter } from '@/features/lecturer/defense_management'
import { useMyWorkload } from '../hooks/useMyWorkload'
import { WorkloadTable, type WorkloadLeadingColumn } from '../components/WorkloadTable'
import { WorkloadSummaryCards } from '../components/WorkloadSummaryCards'
import { WorkloadFormulaNote } from '../components/WorkloadFormulaNote'
import type { MajorWorkload } from '../types'

const MAJOR_COLUMNS: WorkloadLeadingColumn<MajorWorkload>[] = [
  {
    header: 'Ngành',
    render: (m) => (
      <span className="font-semibold text-slate-800">{m.majorName || m.majorCode || '—'}</span>
    ),
    sortValue: (m) => m.majorName || m.majorCode || '',
  },
]

/** Giáo viên xem thống kê giờ đồ án của chính mình trong học kỳ */
export default function MyWorkloadPage() {
  const semesterFilter = useDefenseSemesterFilter()
  const { data, isPending, isError, error } = useMyWorkload(semesterFilter.selectedSemesterId)

  return (
    <div className="w-full space-y-4">
      <div className="flex flex-wrap items-center gap-3">
        <DefenseSemesterFilter filter={semesterFilter} />
      </div>

      {isError ? (
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          {error instanceof Error ? error.message : 'Không tải được thống kê.'}
        </div>
      ) : (
        <>
          <WorkloadSummaryCards workload={data?.teacher.workload} />
          <div className="space-y-2">
            <h2 className="text-sm font-bold text-slate-800">Chi tiết theo ngành</h2>
            {isPending ? (
              <Skeleton className="h-40 w-full rounded-xl" />
            ) : (
              <WorkloadTable
                rows={data?.byMajor ?? []}
                getKey={(m) => m.majorPublicId ?? m.majorCode ?? m.majorName ?? ''}
                getWorkload={(m) => m.workload}
                leadingColumns={MAJOR_COLUMNS}
                total={data?.teacher.workload}
                emptyText="Bạn chưa có giờ hướng dẫn, hội đồng hay phản biện trong học kỳ này"
              />
            )}
          </div>
          <WorkloadFormulaNote coefficients={data?.coefficients} />
        </>
      )}
    </div>
  )
}
