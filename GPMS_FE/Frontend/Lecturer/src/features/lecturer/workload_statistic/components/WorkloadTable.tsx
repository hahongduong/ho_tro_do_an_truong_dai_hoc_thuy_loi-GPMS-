import { useMemo, useState, type ReactNode } from 'react'
import { ArrowDown, ArrowUp, ArrowUpDown } from 'lucide-react'
import { cn } from '@/shared/utils/cn'
import type { WorkloadAmount } from '../types'
import { WORKLOAD_COUNT_COLUMNS, formatHours } from '../utils/workload.utils'

export interface WorkloadLeadingColumn<T> {
  header: string
  className?: string
  render: (row: T) => ReactNode
  /** Có giá trị thì cột được sắp xếp theo chữ */
  sortValue?: (row: T) => string
}

interface WorkloadTableProps<T> {
  rows: T[]
  getKey: (row: T) => string
  getWorkload: (row: T) => WorkloadAmount
  leadingColumns: WorkloadLeadingColumn<T>[]
  total?: WorkloadAmount
  emptyText?: string
}

type SortKey = { kind: 'lead'; index: number } | { kind: 'num'; key: keyof WorkloadAmount }

const collator = new Intl.Collator('vi', { sensitivity: 'base', numeric: true })
const TH = 'px-3 py-2 text-[11px] font-bold uppercase tracking-wide text-slate-600 whitespace-nowrap'
const TD_NUM = 'px-3 py-2 text-right tabular-nums'

interface SortButtonProps {
  active: boolean
  desc: boolean
  onClick: () => void
  align?: 'right'
  children: ReactNode
}

function SortButton({ active, desc, onClick, align, children }: SortButtonProps) {
  const Icon = !active ? ArrowUpDown : desc ? ArrowDown : ArrowUp
  return (
    <button
      type="button"
      onClick={onClick}
      className={cn(
        'inline-flex items-center gap-1 uppercase cursor-pointer hover:text-[#1565C0]',
        align === 'right' && 'justify-end w-full',
        active && 'text-[#1565C0]',
      )}
    >
      {children}
      <Icon className={cn('h-3 w-3', !active && 'opacity-40')} />
    </button>
  )
}

/**
 * Bảng thống kê giờ theo bố cục file Excel mẫu:
 * [cột đầu] | HĐA | Số giờ HĐ (CT, TK, UV) | Phản biện (PB1, PB2) | Tổng giờ
 */
export function WorkloadTable<T>({
  rows,
  getKey,
  getWorkload,
  leadingColumns,
  total,
  emptyText = 'Chưa có dữ liệu',
}: WorkloadTableProps<T>) {
  const [sort, setSort] = useState<{ by: SortKey; desc: boolean } | null>(null)

  const sortedRows = useMemo(() => {
    if (!sort) return rows
    const { by, desc } = sort
    const sign = desc ? -1 : 1
    return [...rows].sort((a, b) => {
      if (by.kind === 'num') {
        return sign * (Number(getWorkload(a)[by.key]) - Number(getWorkload(b)[by.key]))
      }
      const value = leadingColumns[by.index]?.sortValue
      return value ? sign * collator.compare(value(a), value(b)) : 0
    })
  }, [rows, sort, getWorkload, leadingColumns])

  const isActive = (by: SortKey) =>
    !!sort &&
    sort.by.kind === by.kind &&
    (by.kind === 'num'
      ? sort.by.kind === 'num' && sort.by.key === by.key
      : sort.by.kind === 'lead' && sort.by.index === by.index)

  // Bấm lần 1: số giảm dần / chữ tăng dần; lần 2: đảo chiều; lần 3: bỏ sắp xếp
  const toggle = (by: SortKey) => {
    const firstDesc = by.kind === 'num'
    if (!isActive(by)) return setSort({ by, desc: firstDesc })
    if (sort!.desc === firstDesc) return setSort({ by, desc: !firstDesc })
    setSort(null)
  }

  const sortProps = (by: SortKey) => ({
    active: isActive(by),
    desc: !!sort?.desc,
    onClick: () => toggle(by),
  })

  const numHeader = (key: keyof WorkloadAmount, label: string, title?: string) => (
    <th key={key} className={cn(TH, 'text-right')} title={title}>
      <SortButton {...sortProps({ kind: 'num', key })} align="right">
        {label}
      </SortButton>
    </th>
  )

  const [hda, ct, tk, uv, pb1, pb2] = WORKLOAD_COUNT_COLUMNS
  const colSpan = leadingColumns.length + 1 + WORKLOAD_COUNT_COLUMNS.length + 1

  return (
    <div className="relative w-full overflow-auto rounded-xl border border-slate-200 bg-white">
      <table className="w-full text-[13px]">
        <thead className="bg-slate-100 border-b border-slate-200 text-slate-700">
          <tr className="border-b border-slate-200">
            <th rowSpan={2} className={cn(TH, 'w-12 text-center')}>
              STT
            </th>
            {leadingColumns.map((col, index) => (
              <th key={col.header} rowSpan={2} className={cn(TH, 'text-left', col.className)}>
                {col.sortValue ? (
                  <SortButton {...sortProps({ kind: 'lead', index })}>{col.header}</SortButton>
                ) : (
                  col.header
                )}
              </th>
            ))}
            <th rowSpan={2} className={cn(TH, 'text-right border-l border-slate-200')} title={hda.title}>
              <SortButton {...sortProps({ kind: 'num', key: hda.key })} align="right">
                {hda.label}
              </SortButton>
            </th>
            <th colSpan={3} className={cn(TH, 'text-center border-l border-slate-200')}>
              Số giờ HĐ
            </th>
            <th colSpan={2} className={cn(TH, 'text-center border-l border-slate-200')}>
              Phản biện
            </th>
            <th rowSpan={2} className={cn(TH, 'text-right border-l border-slate-200 bg-blue-50/70')}>
              <SortButton {...sortProps({ kind: 'num', key: 'totalHours' })} align="right">
                Tổng giờ
              </SortButton>
            </th>
          </tr>
          <tr>
            {[ct, tk, uv, pb1, pb2].map((c) => numHeader(c.key, c.label, c.title))}
          </tr>
        </thead>
        <tbody>
          {sortedRows.length === 0 ? (
            <tr>
              <td colSpan={colSpan} className="px-3 py-10 text-center text-sm text-slate-500">
                {emptyText}
              </td>
            </tr>
          ) : (
            sortedRows.map((row, i) => {
              const w = getWorkload(row)
              return (
                <tr key={getKey(row)} className="border-b border-slate-100 hover:bg-slate-50/60">
                  <td className="px-3 py-2 text-center text-slate-500 tabular-nums">{i + 1}</td>
                  {leadingColumns.map((col) => (
                    <td key={col.header} className={cn('px-3 py-2', col.className)}>
                      {col.render(row)}
                    </td>
                  ))}
                  {WORKLOAD_COUNT_COLUMNS.map((c, idx) => (
                    <td
                      key={c.key}
                      className={cn(
                        TD_NUM,
                        (idx === 0 || idx === 1 || idx === 4) && 'border-l border-slate-100',
                        Number(w[c.key]) === 0 && 'text-slate-300',
                      )}
                    >
                      {w[c.key]}
                    </td>
                  ))}
                  <td className={cn(TD_NUM, 'border-l border-slate-100 bg-blue-50/40 font-bold text-slate-900')}>
                    {formatHours(w.totalHours)}
                  </td>
                </tr>
              )
            })
          )}
        </tbody>
        {total && sortedRows.length > 0 && (
          <tfoot className="border-t-2 border-slate-200 bg-slate-50 font-bold">
            <tr>
              <td colSpan={leadingColumns.length + 1} className="px-3 py-2.5 text-center text-slate-700">
                Tổng cộng
              </td>
              {WORKLOAD_COUNT_COLUMNS.map((c) => (
                <td key={c.key} className={TD_NUM}>
                  {total[c.key]}
                </td>
              ))}
              <td className={cn(TD_NUM, 'bg-blue-50 text-[#1565C0]')}>{formatHours(total.totalHours)}</td>
            </tr>
          </tfoot>
        )}
      </table>
    </div>
  )
}
