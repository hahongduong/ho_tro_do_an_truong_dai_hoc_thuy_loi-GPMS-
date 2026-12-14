import { Fragment, useMemo, useState } from 'react'
import { CalendarDays, ChevronLeft, ChevronRight, Clock, MapPin } from 'lucide-react'
import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  Skeleton,
} from '@/shared/components/ui'
import { cn } from '@/shared/utils/cn'
import type { StudentScheduleItem } from '../types/schedule.types'
import {
  formatScheduleDate,
  formatScheduleTimeRange,
  scheduleEndMs,
} from '../services/schedule.service'

interface ScheduleCalendarProps {
  schedules: StudentScheduleItem[]
  nowMs: number
  isLoading: boolean
  isError: boolean
}

const WEEKDAYS = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN']

const STATUS_BADGE =
  'inline-flex items-center whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-semibold'

/** Màu theo loại lịch: phản biện xanh dương, bảo vệ tím (cùng màu bảng cũ). */
function typeClasses(item: StudentScheduleItem): string {
  return item.type === 'REVIEW'
    ? 'bg-blue-50 text-blue-700 border-blue-200 hover:bg-blue-100'
    : 'bg-purple-50 text-purple-700 border-purple-200 hover:bg-purple-100'
}

function itemKey(item: StudentScheduleItem): string {
  return `${item.councilCode}-${item.type}-${item.examinerOrder ?? 0}`
}

/** Khóa ngày "yyyy-MM-dd" theo giờ máy người dùng. */
function toDateKey(d: Date): string {
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${mm}-${dd}`
}

/** Tháng mở ra đầu tiên: tháng của lịch sắp tới gần nhất, nếu không có thì lịch gần nhất đã qua, nếu không có thì tháng hiện tại. */
function initialMonth(scheduled: StudentScheduleItem[], nowMs: number): Date {
  const upcoming = scheduled.find((item) => (scheduleEndMs(item) ?? 0) > nowMs)
  const pick = upcoming ?? scheduled[scheduled.length - 1]
  if (pick?.date) {
    const [y, m] = pick.date.split('-').map(Number)
    return new Date(y, m - 1, 1)
  }
  const now = new Date(nowMs)
  return new Date(now.getFullYear(), now.getMonth(), 1)
}

/** 6 tuần (42 ô) bắt đầu từ thứ Hai, phủ trọn tháng đang xem. */
function buildMonthCells(month: Date): Date[] {
  const first = new Date(month.getFullYear(), month.getMonth(), 1)
  const offset = (first.getDay() + 6) % 7 // thứ Hai = 0
  const start = new Date(first.getFullYear(), first.getMonth(), 1 - offset)
  return Array.from(
    { length: 42 },
    (_, i) => new Date(start.getFullYear(), start.getMonth(), start.getDate() + i),
  )
}

function StatusBadge({ item, nowMs }: { item: StudentScheduleItem; nowMs: number }) {
  const endMs = scheduleEndMs(item)
  if (endMs === null) {
    return <span className={`${STATUS_BADGE} border-amber-200 bg-amber-50 text-amber-700`}>Chưa xếp lịch</span>
  }
  return endMs > nowMs ? (
    <span className={`${STATUS_BADGE} border-emerald-200 bg-emerald-50 text-emerald-700`}>Sắp tới</span>
  ) : (
    <span className={`${STATUS_BADGE} border-slate-200 bg-slate-50 text-slate-500`}>Đã qua</span>
  )
}

export function ScheduleCalendar({ schedules, nowMs, isLoading, isError }: ScheduleCalendarProps) {
  const scheduled = useMemo(
    () =>
      schedules
        .filter((item) => item.scheduled && item.date)
        .sort((a, b) =>
          `${a.date} ${a.startTime ?? ''}`.localeCompare(`${b.date} ${b.startTime ?? ''}`),
        ),
    [schedules],
  )
  const unscheduled = useMemo(
    () => schedules.filter((item) => !item.scheduled || !item.date),
    [schedules],
  )

  // null = chưa chọn tháng, tự lấy theo dữ liệu (để khi dữ liệu tải xong lịch nhảy đến đúng tháng)
  const [pickedMonth, setPickedMonth] = useState<Date | null>(null)
  const month = pickedMonth ?? initialMonth(scheduled, nowMs)
  const [selected, setSelected] = useState<StudentScheduleItem | null>(null)

  const cells = buildMonthCells(month)
  const byDate = useMemo(() => {
    const map = new Map<string, StudentScheduleItem[]>()
    for (const item of scheduled) {
      const list = map.get(item.date as string) ?? []
      list.push(item)
      map.set(item.date as string, list)
    }
    return map
  }, [scheduled])

  const todayKey = toDateKey(new Date(nowMs))
  const shiftMonth = (delta: number) =>
    setPickedMonth(new Date(month.getFullYear(), month.getMonth() + delta, 1))
  const goToday = () => {
    const now = new Date(nowMs)
    setPickedMonth(new Date(now.getFullYear(), now.getMonth(), 1))
  }

  return (
    <div className="rounded-xl border border-slate-200 bg-white shadow-xs overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-3 px-5 pt-5 pb-3">
        <h2 className="text-sm font-semibold text-slate-900">Lịch phản biện và bảo vệ</h2>
        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={goToday}>
            Hôm nay
          </Button>
          <Button variant="outline" size="icon" className="h-8 w-8" onClick={() => shiftMonth(-1)} aria-label="Tháng trước">
            <ChevronLeft />
          </Button>
          <span className="min-w-28 text-center text-sm font-semibold text-slate-900">
            Tháng {month.getMonth() + 1}/{month.getFullYear()}
          </span>
          <Button variant="outline" size="icon" className="h-8 w-8" onClick={() => shiftMonth(1)} aria-label="Tháng sau">
            <ChevronRight />
          </Button>
        </div>
      </div>

      <div className="flex items-center gap-4 px-5 pb-3 text-xs text-slate-600">
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-full bg-blue-500" /> Phản biện
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-full bg-purple-500" /> Bảo vệ đồ án
        </span>
      </div>

      {isLoading && (
        <div className="space-y-3 px-5 pb-5">
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-64 w-full" />
        </div>
      )}

      {!isLoading && isError && (
        <p className="px-5 pb-5 text-xs text-rose-600">Không tải được lịch của bạn.</p>
      )}

      {!isLoading && !isError && (
        <>
          <div className="overflow-x-auto">
            <div className="min-w-[700px] border-t border-slate-200" role="grid" aria-label="Lịch phản biện và bảo vệ">
              <div className="grid grid-cols-7 bg-slate-50/75 border-b border-slate-200 text-xs font-semibold text-slate-700">
                {WEEKDAYS.map((d) => (
                  <div key={d} className="py-2.5 text-center">
                    {d}
                  </div>
                ))}
              </div>
              <div className="grid grid-cols-7">
                {cells.map((day) => {
                  const key = toDateKey(day)
                  const inMonth = day.getMonth() === month.getMonth()
                  const items = byDate.get(key) ?? []
                  return (
                    <div
                      key={key}
                      className={cn(
                        'min-h-24 border-b border-r border-slate-100 p-1.5 [&:nth-child(7n)]:border-r-0',
                        !inMonth && 'bg-slate-50/60',
                      )}
                    >
                      <div className="mb-1 flex justify-end">
                        <span
                          className={cn(
                            'inline-flex h-6 w-6 items-center justify-center rounded-full text-xs',
                            inMonth ? 'text-slate-700' : 'text-slate-400',
                            key === todayKey && 'bg-blue-600 font-semibold text-white',
                          )}
                        >
                          {day.getDate()}
                        </span>
                      </div>
                      <div className="space-y-1">
                        {items.map((item) => (
                          <button
                            key={itemKey(item)}
                            type="button"
                            onClick={() => setSelected(item)}
                            className={cn(
                              'block w-full cursor-pointer truncate rounded-md border px-1.5 py-1 text-left text-[11px] font-medium transition-colors',
                              typeClasses(item),
                            )}
                            title={`${item.title} · ${formatScheduleTimeRange(item.startTime, item.endTime)}`}
                          >
                            <span className="font-semibold">{item.startTime?.slice(0, 5)}</span> {item.title}
                          </button>
                        ))}
                      </div>
                    </div>
                  )
                })}
              </div>
            </div>
          </div>

          {schedules.length === 0 && (
            <p className="px-5 py-4 text-xs text-slate-500">Bạn chưa có lịch phản biện hoặc bảo vệ nào.</p>
          )}

          {unscheduled.length > 0 && (
            <div className="px-5 py-4">
              <h3 className="mb-2 text-xs font-semibold text-slate-900">Chưa xếp lịch</h3>
              <div className="flex flex-wrap gap-2">
                {unscheduled.map((item) => (
                  <button
                    key={itemKey(item)}
                    type="button"
                    onClick={() => setSelected(item)}
                    className={cn(
                      'cursor-pointer rounded-full border px-3 py-1 text-xs font-semibold transition-colors',
                      typeClasses(item),
                    )}
                  >
                    {item.title}
                  </button>
                ))}
              </div>
            </div>
          )}
        </>
      )}

      <Dialog open={selected !== null} onOpenChange={(open) => !open && setSelected(null)}>
        <DialogContent>
          {selected && (
            <>
              <DialogHeader>
                <DialogTitle>{selected.title}</DialogTitle>
                <DialogDescription>{selected.semesterName}</DialogDescription>
              </DialogHeader>
              <div>
                <StatusBadge item={selected} nowMs={nowMs} />
              </div>
              <div className="space-y-2 text-sm text-slate-700">
                <p className="flex items-center gap-2">
                  <CalendarDays className="h-4 w-4 text-slate-400" />
                  {formatScheduleDate(selected.date)}
                </p>
                <p className="flex items-center gap-2">
                  <Clock className="h-4 w-4 text-slate-400" />
                  {formatScheduleTimeRange(selected.startTime, selected.endTime)}
                </p>
                <p className="flex items-center gap-2">
                  <MapPin className="h-4 w-4 text-slate-400" />
                  {selected.location || '—'}
                </p>
              </div>
              <div className="grid grid-cols-[150px_1fr] gap-x-2 gap-y-1.5 border-t border-slate-100 pt-3 text-sm text-slate-900">
                <span className="text-slate-600">Hội đồng:</span>
                <span>{selected.councilName}</span>
                {selected.participants.map((p, idx) => (
                  <Fragment key={`${p.role}-${p.fullName}-${idx}`}>
                    <span className="text-slate-600">{p.role}:</span>
                    <span>{p.fullName}</span>
                  </Fragment>
                ))}
                {selected.note && (
                  <>
                    <span className="text-slate-600">Ghi chú:</span>
                    <span>{selected.note}</span>
                  </>
                )}
              </div>
            </>
          )}
        </DialogContent>
      </Dialog>
    </div>
  )
}
