import React from 'react'
import { cn } from '@/shared/utils/cn'
import { formatScoreVi } from '../utils/scoreFormat'

/**
 * Bảng tiêu chí chấm điểm dùng chung cho 3 phiếu (Hướng dẫn, Phản biện, Hội đồng):
 * cột Tiêu chí đánh giá | Trọng số | Điểm tối đa | Điểm đánh giá, dòng TỔNG | 100% | 10 | điểm.
 * Số hiển thị dạng dấu phẩy (0,5 / 7,9), chữ màu đen; ô nhập là input số có mũi tên tăng/giảm,
 * chưa chấm thì để trống.
 */

export interface RubricTableCriteria {
  id: string
  name: string
  weight: number // %
}

export interface RubricTableGroup {
  id: string
  name: string
  criteria: RubricTableCriteria[]
}

interface RubricScoreTableProps {
  groups: RubricTableGroup[]
  values: Record<string, string>
  onChange: (criteriaId: string, value: string) => void
  disabled?: boolean
  /** Lỗi của từng ô (hiện dòng đỏ dưới ô) */
  errors?: Record<string, string | null | undefined>
  /** Tổng điểm hiển thị ở dòng TỔNG; null = chưa có */
  total: number | null
  className?: string
  /**
   * Ô nhập dạng chữ (type="text") thay cho type="number": nhận được nguyên chuỗi người dùng gõ
   * (vd "a") để tự báo lỗi. Mặc định tắt (giữ input số có mũi tên tăng/giảm).
   */
  textInput?: boolean
}

// Điểm tối đa của tiêu chí trên thang 10 = trọng số / 10 (5% -> 0,5)
const maxScore = (weight: number) => (weight / 10).toFixed(1).replace('.', ',')

export const RubricScoreTable: React.FC<RubricScoreTableProps> = ({
  groups,
  values,
  onChange,
  disabled = false,
  errors,
  total,
  className,
  textInput = false,
}) => (
  <div className={cn('border border-slate-200 rounded-xl overflow-x-auto shadow-2xs', className)}>
    <table className="w-full text-left border-collapse text-xs text-slate-900">
      <thead>
        <tr className="bg-slate-50 border-b border-slate-200 text-slate-700 font-extrabold">
          <th className="p-3 min-w-[160px]">Tiêu chí đánh giá</th>
          <th className="p-3 text-center w-20 whitespace-nowrap">Trọng số</th>
          <th className="p-3 text-center w-24 whitespace-nowrap">Điểm tối đa</th>
          <th className="p-3 text-center w-36 whitespace-nowrap">Điểm đánh giá</th>
        </tr>
      </thead>
      <tbody className="divide-y divide-slate-100">
        {groups.map((group, gIdx) => {
          const groupWeight = group.criteria.reduce((s, c) => s + c.weight, 0)
          // Nhóm chỉ có 1 tiêu chí trùng tên nhóm: gộp thành 1 dòng
          const single = group.criteria.length === 1 && group.criteria[0].name === group.name
          return (
            <React.Fragment key={group.id}>
              {!single && (
                <tr className="bg-slate-50/80 font-extrabold">
                  <td className="p-3">
                    {gIdx + 1}. {group.name}
                  </td>
                  <td className="p-3 text-center">{groupWeight}%</td>
                  <td className="p-3 text-center">{maxScore(groupWeight)}</td>
                  <td className="p-3 text-center text-slate-400 font-medium">—</td>
                </tr>
              )}
              {group.criteria.map((c, cIdx) => {
                const error = errors?.[c.id]
                return (
                  <tr key={c.id} className="hover:bg-slate-50/50 align-top">
                    <td className={cn('p-3', single ? 'font-bold' : 'pl-7 font-medium')}>
                      {single ? `${gIdx + 1}. ${c.name}` : `${gIdx + 1}.${cIdx + 1} ${c.name}`}
                    </td>
                    <td className="p-3 text-center font-semibold">{c.weight}%</td>
                    <td className="p-3 text-center font-semibold">{maxScore(c.weight)}</td>
                    <td className="p-3 text-center whitespace-nowrap">
                      <div className="inline-flex items-center gap-1.5">
                        <input
                          type={textInput ? 'text' : 'number'}
                          inputMode="decimal"
                          min={0}
                          max={10}
                          step={0.1}
                          disabled={disabled}
                          value={values[c.id] ?? ''}
                          onChange={(e) => onChange(c.id, e.target.value)}
                          placeholder="0"
                          aria-label={`Điểm ${c.name}`}
                          aria-invalid={Boolean(error)}
                          className={cn(
                            'w-20 h-8 pl-2 pr-1 rounded-lg border font-bold text-center text-slate-900 text-xs outline-none bg-white placeholder:text-slate-300 placeholder:font-medium focus:border-[#1565C0] focus:ring-2 focus:ring-[#1565C0]/15 disabled:bg-slate-50 disabled:text-slate-700',
                            error ? 'border-[#DC2626]' : 'border-slate-300',
                          )}
                        />
                        <span className="text-slate-400 font-semibold">/ 10</span>
                      </div>
                      {error && <div className="text-[10.5px] font-bold text-[#DC2626] mt-0.5 whitespace-normal">{error}</div>}
                    </td>
                  </tr>
                )
              })}
            </React.Fragment>
          )
        })}
        <tr className="bg-slate-100/80 border-t-2 border-slate-200 font-extrabold">
          <td className="p-3 uppercase tracking-wide">Tổng</td>
          <td className="p-3 text-center">100%</td>
          <td className="p-3 text-center">10</td>
          <td className="p-3 text-center text-sm" data-testid="rubric-total">
            {formatScoreVi(total)}
          </td>
        </tr>
      </tbody>
    </table>
  </div>
)
