import {
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/shared/components/ui'
import { cn, formatDate } from '@/shared/utils'
import { milestoneScheduleNotes } from '../services/schedule.service'
import type { MilestoneProgress, MilestoneState } from '../types/deadline.types'
import type { StudentScheduleItem } from '../types/schedule.types'

interface DeadlineProgressProps {
  milestones: MilestoneProgress[]
  /** Lịch phản biện / bảo vệ của sinh viên, dùng cho cột Ghi chú. */
  schedules: StudentScheduleItem[]
  semesterName?: string
  isLoading: boolean
  isError: boolean
}

const STATE_LABEL: Record<MilestoneState, string> = {
  done: 'Đã kết thúc',
  active: 'Đang diễn ra',
  upcoming: 'Chưa diễn ra',
  unscheduled: 'Chưa thiết lập',
}

const STATE_TONE: Record<MilestoneState, string> = {
  done: 'border-emerald-200 bg-emerald-50 text-emerald-700',
  active: 'border-blue-200 bg-blue-50 text-blue-700',
  upcoming: 'border-amber-200 bg-amber-50 text-amber-700',
  unscheduled: 'border-slate-200 bg-slate-50 text-slate-500',
}

export function DeadlineProgress({
  milestones,
  schedules,
  semesterName,
  isLoading,
  isError,
}: DeadlineProgressProps) {
  return (
    <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs space-y-5">
      <div>
        <h2 className="text-sm font-semibold text-slate-900">Lịch đồ án</h2>
        {semesterName && <p className="text-xs text-slate-500">{semesterName}</p>}
      </div>

      {isLoading && (
        <div className="space-y-3">
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-10 w-full" />
        </div>
      )}

      {isError && (
        <p className="text-xs text-rose-600">Không tải được các mốc thời hạn của học kỳ.</p>
      )}

      {!isLoading && !isError && milestones.length === 0 && (
        <p className="text-xs text-slate-500">Học kỳ hiện tại chưa có mốc thời hạn nào.</p>
      )}

      {!isLoading && milestones.length > 0 && (
        <div className="overflow-hidden rounded-lg border border-slate-200">
          <Table aria-label="Lịch đồ án" className="min-w-[900px] text-xs">
            <TableHeader className="border-b">
              <TableRow>
                <TableHead className="w-14 px-3 text-center">STT</TableHead>
                <TableHead className="px-3">Tên</TableHead>
                <TableHead className="w-40 px-3 whitespace-nowrap">Thời gian bắt đầu</TableHead>
                <TableHead className="w-40 px-3 whitespace-nowrap">Thời gian kết thúc</TableHead>
                <TableHead className="w-72 px-3">Ghi chú</TableHead>
                <TableHead className="w-32 px-3">Trạng thái</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {milestones.map((m, index) => {
                const notes = milestoneScheduleNotes(m.code, schedules)
                const isScheduled = m.state !== 'unscheduled'
                return (
                  <TableRow
                    key={m.templateId}
                    className={cn(m.state === 'active' && 'bg-blue-50/60')}
                  >
                    <TableCell className="px-3 py-3 text-center text-slate-500">
                      {index + 1}
                    </TableCell>
                    <TableCell className="px-3 py-3 font-medium text-slate-900">
                      {m.name}
                    </TableCell>
                    <TableCell className="px-3 py-3 whitespace-nowrap">
                      {isScheduled ? formatDate(m.startDate, 'full') : '—'}
                    </TableCell>
                    <TableCell className="px-3 py-3 whitespace-nowrap">
                      {isScheduled ? formatDate(m.endDate, 'full') : '—'}
                    </TableCell>
                    <TableCell className="px-3 py-3">
                      {notes.length === 0
                        ? '—'
                        : notes.map((note) => <p key={note}>{note}</p>)}
                    </TableCell>
                    <TableCell className="px-3 py-3">
                      <span
                        className={cn(
                          'inline-flex items-center whitespace-nowrap rounded-full border px-2.5 py-0.5 font-semibold',
                          STATE_TONE[m.state],
                        )}
                      >
                        {STATE_LABEL[m.state]}
                      </span>
                    </TableCell>
                  </TableRow>
                )
              })}
            </TableBody>
          </Table>
        </div>
      )}
    </div>
  )
}
