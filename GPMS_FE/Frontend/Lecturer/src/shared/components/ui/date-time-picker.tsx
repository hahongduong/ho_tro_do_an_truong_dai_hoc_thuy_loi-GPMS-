import * as React from 'react'
import { createPortal } from 'react-dom'
import { CalendarDays, Check } from 'lucide-react'
import { cn } from '@/shared/utils/cn'

export interface DateTimePickerProps {
  /** "YYYY-MM-DDTHH:mm", chuỗi rỗng = chưa chọn */
  value: string
  onChange: (value: string) => void
  /** Ngày sớm nhất / muộn nhất được chọn trên lịch (YYYY-MM-DD) */
  minDay?: string
  maxDay?: string
  /** Khoảng ngày được tô nền trên lịch (YYYY-MM-DD) */
  rangeStart?: string
  rangeEnd?: string
  /** Giờ tự điền khi mới chọn ngày */
  defaultTime?: string
  'aria-label'?: string
}

const WEEKDAYS = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN']
const POPOVER_WIDTH = 440

const pad = (n: number) => String(n).padStart(2, '0')
const toDay = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`

/** "2026-11-07T14:30" → "07/11/2026 14:30" */
const toText = (value: string) => {
  const m = value.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/)
  return m ? `${m[3]}/${m[2]}/${m[1]} ${m[4]}:${m[5]}` : ''
}

/** "7/11/2026 14:30" (giờ có thể bỏ trống) → "2026-11-07T14:30"; sai định dạng → null */
const parseText = (text: string, defaultTime: string) => {
  const m = text.trim().match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})(?:\s+(\d{1,2})[:h](\d{2}))?$/)
  if (!m) return null
  const [day, month, year] = [Number(m[1]), Number(m[2]), Number(m[3])]
  const date = new Date(year, month - 1, day)
  // Loại ngày không tồn tại (31/02...)
  if (date.getMonth() !== month - 1 || date.getDate() !== day) return null
  if (m[4] === undefined) return `${toDay(date)}T${defaultTime}`
  const [hour, minute] = [Number(m[4]), Number(m[5])]
  if (hour > 23 || minute > 59) return null
  return `${toDay(date)}T${pad(hour)}:${pad(minute)}`
}

const monthOf = (day: string) => {
  const [y, m] = day.split('-').map(Number)
  return new Date(y, m - 1, 1)
}

/** Một cột cuộn chọn giờ hoặc phút; tự cuộn tới giá trị đang chọn */
function TimeColumn({
  label,
  count,
  selected,
  disabled,
  onSelect,
}: {
  label: string
  count: number
  selected: string
  disabled: boolean
  onSelect: (value: string) => void
}) {
  const listRef = React.useRef<HTMLDivElement>(null)

  // Chỉ cuộn trong cột (scrollIntoView sẽ kéo cả trang)
  React.useLayoutEffect(() => {
    const list = listRef.current
    const item = list?.children[Number(selected)] as HTMLElement | undefined
    if (list && item) list.scrollTop = item.offsetTop - (list.clientHeight - item.offsetHeight) / 2
  }, [selected])

  return (
    <div className="w-[68px] flex flex-col">
      <span className="h-8 flex items-center justify-center rounded-md border border-slate-200 text-xs font-bold text-slate-700">
        {label}
      </span>
      {/* flex-1 + absolute: chiều cao cột bám theo lưới lịch bên trái */}
      <div className="relative flex-1 mt-2">
        <div
          ref={listRef}
          role="listbox"
          aria-label={`Chọn ${label.toLowerCase()}`}
          className="absolute inset-0 overflow-y-auto overscroll-contain [scrollbar-width:thin]"
        >
          {Array.from({ length: count }, (_, i) => {
            const option = pad(i)
            const isSelected = !disabled && option === selected
            return (
              <button
                key={option}
                type="button"
                role="option"
                aria-selected={isSelected}
                disabled={disabled}
                onClick={() => onSelect(option)}
                className={cn(
                  'w-full h-8 pl-3 pr-2 flex items-center justify-between rounded-md text-[13px] text-slate-700 hover:bg-slate-100 cursor-pointer disabled:text-slate-300 disabled:cursor-not-allowed disabled:hover:bg-transparent',
                  isSelected && 'bg-blue-50 font-bold text-[#1565C0] hover:bg-blue-100',
                )}
              >
                <span>{option}</span>
                {isSelected && <Check className="w-3.5 h-3.5" />}
              </button>
            )
          })}
        </div>
      </div>
    </div>
  )
}

export function DateTimePicker({
  value,
  onChange,
  minDay,
  maxDay,
  rangeStart,
  rangeEnd,
  defaultTime = '00:00',
  'aria-label': ariaLabel,
}: DateTimePickerProps) {
  const selectedDay = value.slice(0, 10)
  const time = value.slice(11, 16) || defaultTime
  const today = toDay(new Date())

  const [open, setOpen] = React.useState(false)
  const [draft, setDraft] = React.useState<string | null>(null)
  const [viewMonth, setViewMonth] = React.useState(() => monthOf(today))
  const [position, setPosition] = React.useState({ top: 0, left: 0 })
  const anchorRef = React.useRef<HTMLDivElement>(null)
  const popoverRef = React.useRef<HTMLDivElement>(null)

  const openPicker = () => {
    if (open) return
    // Chưa có giá trị: mở ở tháng của mốc còn lại, hoặc tháng hiện tại nếu nằm trong khoảng cho phép
    let anchorDay = selectedDay || rangeStart || rangeEnd || today
    if (!selectedDay) {
      if (minDay && anchorDay < minDay) anchorDay = minDay
      if (maxDay && anchorDay > maxDay) anchorDay = maxDay
    }
    setViewMonth(monthOf(anchorDay))
    setOpen(true)
  }

  // Popover render ra body (bảng có overflow nên sẽ bị cắt nếu đặt tại chỗ), tự lật lên khi thiếu chỗ bên dưới
  React.useLayoutEffect(() => {
    if (!open) return
    const place = () => {
      const rect = anchorRef.current?.getBoundingClientRect()
      if (!rect) return
      const height = popoverRef.current?.offsetHeight ?? 0
      const below = rect.bottom + 4
      const above = rect.top - height - 4
      const fitsBelow = below + height <= window.innerHeight - 8
      const top = fitsBelow ? below : above >= 8 ? above : Math.max(8, window.innerHeight - height - 8)
      const left = Math.max(8, Math.min(rect.left, window.innerWidth - POPOVER_WIDTH - 8))
      setPosition({ top, left })
    }
    place()
    window.addEventListener('resize', place)
    window.addEventListener('scroll', place, true)
    return () => {
      window.removeEventListener('resize', place)
      window.removeEventListener('scroll', place, true)
    }
  }, [open, viewMonth])

  React.useEffect(() => {
    if (!open) return
    const isOutside = (node: EventTarget | null) =>
      !anchorRef.current?.contains(node as Node) && !popoverRef.current?.contains(node as Node)
    const onPointer = (e: Event) => {
      if (isOutside(e.target)) setOpen(false)
    }
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', onPointer)
    document.addEventListener('focusin', onPointer)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('mousedown', onPointer)
      document.removeEventListener('focusin', onPointer)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [open])

  const pick = (day: string, nextTime: string) => {
    setDraft(null)
    onChange(`${day}T${nextTime}`)
  }

  // Đổi giờ khi chưa chọn ngày thì chưa biết áp vào ngày nào → khóa phần giờ
  const timeDisabled = !selectedDay
  const [hour, minute] = time.split(':')

  // Lưới 6 tuần, bắt đầu từ thứ Hai
  const year = viewMonth.getFullYear()
  const month = viewMonth.getMonth()
  const offset = (viewMonth.getDay() + 6) % 7
  const days = Array.from({ length: 42 }, (_, i) => new Date(year, month, i - offset + 1))

  // Danh sách năm: theo khoảng được phép chọn, không có thì ±5 năm; luôn gồm năm đang xem
  const firstYear = Math.min(year, minDay ? Number(minDay.slice(0, 4)) : year - 5)
  const lastYear = Math.max(year, maxDay ? Number(maxDay.slice(0, 4)) : year + 5)
  const years = Array.from({ length: lastYear - firstYear + 1 }, (_, i) => firstYear + i)
  const isMonthDisabled = (m: number) => {
    const key = `${year}-${pad(m + 1)}`
    return Boolean((minDay && key < minDay.slice(0, 7)) || (maxDay && key > maxDay.slice(0, 7)))
  }
  const selectClass =
    'h-8 flex-1 rounded-md border border-slate-200 bg-white px-2 text-xs font-bold text-slate-700 cursor-pointer'

  return (
    <div ref={anchorRef} className="relative">
      <input
        type="text"
        value={draft ?? toText(value)}
        onChange={(e) => {
          const text = e.target.value
          setDraft(text)
          if (!text.trim()) {
            onChange('')
            return
          }
          const parsed = parseText(text, defaultTime)
          if (parsed) {
            setViewMonth(monthOf(parsed.slice(0, 10)))
            onChange(parsed)
          }
        }}
        onBlur={() => setDraft(null)}
        onFocus={openPicker}
        onClick={openPicker}
        onKeyDown={(e) => {
          if (e.key === 'Enter') {
            setDraft(null)
            setOpen(false)
          }
          if (e.key === 'Tab') setOpen(false)
        }}
        placeholder="dd/mm/yyyy hh:mm"
        aria-label={ariaLabel}
        autoComplete="off"
        className="w-full h-9 pl-3 pr-9 rounded-lg border border-slate-200 bg-white text-xs font-mono font-medium text-slate-700 placeholder:text-slate-400 focus:border-[#1565C0] focus:ring-2 focus:ring-blue-100 focus:outline-none shadow-2xs transition"
      />
      <button
        type="button"
        tabIndex={-1}
        onClick={() => (open ? setOpen(false) : openPicker())}
        aria-label="Mở lịch"
        className="absolute right-1 top-1 p-1.5 rounded-md text-slate-400 hover:text-[#1565C0] hover:bg-blue-50 cursor-pointer"
      >
        <CalendarDays className="w-4 h-4" />
      </button>

      {open &&
        createPortal(
          <div
            ref={popoverRef}
            role="dialog"
            aria-label="Chọn ngày giờ"
            style={{ top: position.top, left: position.left, width: POPOVER_WIDTH }}
            className="fixed z-[60] rounded-xl border border-slate-200 bg-white p-3 shadow-xl"
          >
            <div className="flex gap-3">
              <div className="flex-1">
                <div className="flex gap-2">
                  <select
                    value={month}
                    onChange={(e) => setViewMonth(new Date(year, Number(e.target.value), 1))}
                    aria-label="Chọn tháng"
                    className={selectClass}
                  >
                    {Array.from({ length: 12 }, (_, i) => (
                      <option key={i} value={i} disabled={isMonthDisabled(i)}>
                        Tháng {i + 1}
                      </option>
                    ))}
                  </select>
                  <select
                    value={year}
                    onChange={(e) => setViewMonth(new Date(Number(e.target.value), month, 1))}
                    aria-label="Chọn năm"
                    className={selectClass}
                  >
                    {years.map((y) => (
                      <option key={y} value={y}>
                        {y}
                      </option>
                    ))}
                  </select>
                </div>

            <div className="mt-2 grid grid-cols-7 text-center">
              {WEEKDAYS.map((w) => (
                <span key={w} className="py-1 text-[11px] font-bold text-slate-400">
                  {w}
                </span>
              ))}
              {days.map((date) => {
                const day = toDay(date)
                const isSelected = day === selectedDay
                const isDisabled = Boolean((minDay && day < minDay) || (maxDay && day > maxDay))
                const inRange = Boolean(rangeStart && rangeEnd && day >= rangeStart && day <= rangeEnd)
                return (
                  <div key={day} className={cn('py-px', inRange && 'bg-blue-50')}>
                    <button
                      type="button"
                      disabled={isDisabled}
                      onClick={() => {
                        pick(day, time)
                        setViewMonth(monthOf(day))
                      }}
                      aria-label={`${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()}`}
                      aria-pressed={isSelected}
                      className={cn(
                        'h-8 w-8 rounded-lg text-xs font-semibold text-slate-700 cursor-pointer hover:bg-blue-100',
                        date.getMonth() !== month && 'text-slate-400 font-normal',
                        day === today && 'ring-1 ring-inset ring-[#1565C0]',
                        isSelected && 'bg-[#1565C0] text-white font-bold hover:bg-[#0D47A1]',
                        isDisabled && 'text-slate-300 cursor-not-allowed hover:bg-transparent',
                      )}
                    >
                      {date.getDate()}
                    </button>
                  </div>
                )
              })}
            </div>

              </div>

              <div className="flex gap-1.5 border-l border-slate-100 pl-3">
                <TimeColumn
                  label="Giờ"
                  count={24}
                  selected={hour}
                  disabled={timeDisabled}
                  onSelect={(h) => pick(selectedDay, `${h}:${minute}`)}
                />
                <TimeColumn
                  label="Phút"
                  count={60}
                  selected={minute}
                  disabled={timeDisabled}
                  onSelect={(m) => pick(selectedDay, `${hour}:${m}`)}
                />
              </div>
            </div>

            <div className="mt-2.5 border-t border-slate-100 pt-2.5 flex items-center justify-between">
              <button
                type="button"
                onClick={() => {
                  setDraft(null)
                  onChange('')
                }}
                disabled={!value}
                className="h-8 px-2 rounded-md text-xs font-semibold text-slate-500 hover:bg-slate-100 cursor-pointer disabled:cursor-not-allowed disabled:opacity-50"
              >
                Xóa
              </button>
              <button
                type="button"
                onClick={() => setOpen(false)}
                className="h-8 px-4 rounded-lg bg-[#1565C0] hover:bg-[#0D47A1] text-white text-xs font-bold cursor-pointer"
              >
                Xong
              </button>
            </div>
          </div>,
          document.body,
        )}
    </div>
  )
}
