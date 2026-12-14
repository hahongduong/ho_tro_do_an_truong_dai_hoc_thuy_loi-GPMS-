import { Info } from 'lucide-react'
import type { WorkloadCoefficients } from '../types'
import { workloadFormula } from '../utils/workload.utils'

/** Dòng ghi chú công thức quy đổi giờ */
export function WorkloadFormulaNote({ coefficients }: { coefficients?: WorkloadCoefficients }) {
  if (!coefficients) return null
  return (
    <div className="flex items-start gap-2 rounded-xl border border-blue-100 bg-blue-50/60 px-4 py-2.5 text-xs text-slate-700">
      <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#1565C0]" />
      <div>
        <span className="font-semibold">{workloadFormula(coefficients)}</span>
        <span className="block text-slate-500 mt-0.5">
          HĐA: số đồ án hướng dẫn · CT / TK / UV: số sinh viên bảo vệ ở hội đồng theo vai trò Chủ tịch / Thư ký / Ủy viên ·
          PB1 / PB2: số đồ án phản biện
        </span>
      </div>
    </div>
  )
}
