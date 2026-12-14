import { Clock, GraduationCap, ShieldCheck, Users } from 'lucide-react'
import type { WorkloadAmount } from '../types'
import { formatHours } from '../utils/workload.utils'

/** 4 ô tổng: tổng giờ, giờ hướng dẫn, giờ hội đồng, giờ phản biện */
export function WorkloadSummaryCards({ workload }: { workload?: WorkloadAmount }) {
  const w = workload
  const items = [
    { label: 'Tổng giờ', value: w?.totalHours, sub: 'Giờ quy đổi trong học kỳ', icon: Clock, accent: true },
    { label: 'Hướng dẫn', value: w?.supervisingHours, sub: `${w?.supervisedCount ?? 0} đồ án`, icon: GraduationCap },
    {
      label: 'Hội đồng',
      value: w?.councilHours,
      sub: `CT ${w?.chairpersonCount ?? 0} · TK ${w?.secretaryCount ?? 0} · UV ${w?.councilMemberCount ?? 0}`,
      icon: Users,
    },
    {
      label: 'Phản biện',
      value: w?.examinerHours,
      sub: `PB1 ${w?.examiner1Count ?? 0} · PB2 ${w?.examiner2Count ?? 0}`,
      icon: ShieldCheck,
    },
  ]
  return (
    <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
      {items.map(({ label, value, sub, icon: Icon, accent }) => (
        <div
          key={label}
          className={
            accent
              ? 'rounded-2xl border border-blue-200 bg-blue-50/70 p-4'
              : 'rounded-2xl border border-slate-200 bg-white p-4'
          }
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-600">{label}</span>
            <Icon className={accent ? 'h-4 w-4 text-[#1565C0]' : 'h-4 w-4 text-slate-400'} />
          </div>
          <div className={accent ? 'mt-1 text-2xl font-bold text-[#1565C0] tabular-nums' : 'mt-1 text-2xl font-bold text-slate-900 tabular-nums'}>
            {formatHours(value)}
            <span className="ml-1 text-xs font-semibold text-slate-500">giờ</span>
          </div>
          <div className="mt-0.5 text-[11px] text-slate-500">{sub}</div>
        </div>
      ))}
    </div>
  )
}
