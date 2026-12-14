import React from 'react'
import { Search } from 'lucide-react'
import { cn } from '@/shared/utils/cn'
import { formatScoreVi } from '../utils/scoreFormat'

/**
 * Cột danh sách sinh viên bên trái dùng chung cho 3 tab của Hội đồng (Phản biện, Lịch bảo vệ, Chấm điểm):
 * cùng 1 kiểu thanh lọc, ô tìm kiếm, thẻ sinh viên và badge trạng thái.
 */

export interface StudentListFilterOption<T extends string> {
  value: T
  label: string
  count: number
}

interface StudentListFilterProps<T extends string> {
  options: StudentListFilterOption<T>[]
  value: T
  onChange: (value: T) => void
  search: string
  onSearchChange: (value: string) => void
}

export function StudentListFilter<T extends string>({
  options,
  value,
  onChange,
  search,
  onSearchChange,
}: StudentListFilterProps<T>) {
  return (
    <div className="p-3 border-b border-slate-100 bg-slate-50/70 space-y-2.5 shrink-0">
      <div
        role="tablist"
        aria-label="Lọc sinh viên"
        className="grid gap-1 bg-slate-200/60 p-1 rounded-xl"
        style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}
      >
        {options.map((opt) => {
          const active = opt.value === value
          return (
            <button
              key={opt.value}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => onChange(opt.value)}
              className={cn(
                'h-8 rounded-lg transition cursor-pointer text-xs whitespace-nowrap',
                active
                  ? 'bg-white shadow-2xs font-extrabold text-[#1565C0]'
                  : 'text-slate-600 hover:text-slate-900 font-bold',
              )}
            >
              {opt.label}{' '}
              <span
                className={cn(
                  'ml-0.5 px-1.5 rounded-full text-[10.5px]',
                  active ? 'bg-blue-50 text-[#1565C0]' : 'bg-slate-200 text-slate-600',
                )}
              >
                {opt.count}
              </span>
            </button>
          )
        })}
      </div>

      <div className="relative">
        <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
        <input
          type="text"
          value={search}
          onChange={(e) => onSearchChange(e.target.value)}
          placeholder="Tìm tên SV, MSSV, đề tài..."
          aria-label="Tìm sinh viên"
          className="w-full h-9 text-xs pl-8 pr-3 rounded-xl bg-white border border-slate-200 text-slate-800 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-[#1565C0]/20 focus:border-[#1565C0] transition"
        />
      </div>
    </div>
  )
}

interface StudentListCardProps {
  studentName: string
  studentCode: string
  /** Dòng phụ sau MSSV, ví dụ mã Hội đồng, ca bảo vệ */
  meta?: string | null
  topicName: string | null
  /** Badge góc phải (trạng thái phiếu / ca) */
  badge?: React.ReactNode
  /** Dòng cuối thẻ (GVHD, nút xếp ca, thứ tự PB...) */
  footer?: React.ReactNode
  selected?: boolean
  onClick?: () => void
}

export const StudentListCard: React.FC<StudentListCardProps> = ({
  studentName,
  studentCode,
  meta,
  topicName,
  badge,
  footer,
  selected = false,
  onClick,
}) => {
  const clickable = Boolean(onClick)
  return (
    <div
      role={clickable ? 'button' : undefined}
      tabIndex={clickable ? 0 : undefined}
      aria-pressed={clickable ? selected : undefined}
      onClick={onClick}
      onKeyDown={(e) => {
        if (clickable && (e.key === 'Enter' || e.key === ' ')) {
          e.preventDefault()
          onClick?.()
        }
      }}
      className={cn(
        'p-3 rounded-xl border bg-white transition select-none',
        clickable && 'cursor-pointer',
        selected
          ? 'border-[#1565C0] bg-blue-50/40 ring-2 ring-[#1565C0]/15'
          : 'border-slate-200 hover:border-slate-300 hover:bg-slate-50/60',
      )}
    >
      <div className="flex items-start justify-between gap-2">
        <span
          className={cn(
            'font-extrabold text-[13px] truncate',
            selected ? 'text-[#1565C0]' : 'text-slate-900',
          )}
        >
          {studentName}
        </span>
        {badge}
      </div>
      <div className="text-[11px] text-slate-500 font-mono mt-0.5">
        {studentCode}
        {meta ? ` · ${meta}` : ''}
      </div>
      <div className="text-[11.5px] text-slate-600 line-clamp-2 leading-snug mt-1" title={topicName ?? ''}>
        {topicName || 'Chưa có tên đề tài'}
      </div>
      {footer && (
        <div className="mt-2 pt-2 border-t border-slate-100 flex items-center justify-between gap-2 text-[11px]">
          {footer}
        </div>
      )}
    </div>
  )
}

const BADGE_BASE = 'px-2 py-0.5 rounded-md text-[10.5px] font-bold border shrink-0 whitespace-nowrap'

/** Badge trạng thái phiếu chấm của tôi: "Đã chấm · 8,5" / "Lưu nháp" / "Chưa chấm" */
export const SheetStatusBadge: React.FC<{
  status: 'DRAFT' | 'SUBMITTED' | null | undefined
  score: number | null | undefined
}> = ({ status, score }) => {
  if (status === 'SUBMITTED') {
    return (
      <span className={cn(BADGE_BASE, 'bg-emerald-50 text-emerald-700 border-emerald-200')}>
        Đã chấm{score !== null && score !== undefined ? ` · ${formatScoreVi(score)}` : ''}
      </span>
    )
  }
  if (status === 'DRAFT') {
    return <span className={cn(BADGE_BASE, 'bg-amber-50 text-amber-700 border-amber-200')}>Lưu nháp</span>
  }
  return <span className={cn(BADGE_BASE, 'bg-slate-100 text-slate-600 border-slate-200')}>Chưa chấm</span>
}

/** Badge ca bảo vệ: "Ca 1" (đã xếp) / "Chưa xếp ca" */
export const ShiftBadge: React.FC<{ label: string | null }> = ({ label }) =>
  label ? (
    <span className={cn(BADGE_BASE, 'bg-amber-50 text-amber-800 border-amber-200')}>{label}</span>
  ) : (
    <span className={cn(BADGE_BASE, 'bg-slate-100 text-slate-600 border-slate-200')}>Chưa xếp ca</span>
  )

/** Khung danh sách cuộn + thông báo rỗng */
export const StudentListBody: React.FC<{
  isEmpty: boolean
  emptyText: string
  children: React.ReactNode
}> = ({ isEmpty, emptyText, children }) => (
  <div className="flex-1 overflow-y-auto p-3 space-y-2.5 min-h-0 max-h-[720px]">
    {isEmpty ? <div className="py-12 text-center text-xs text-slate-400 italic">{emptyText}</div> : children}
  </div>
)
