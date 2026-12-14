import React, { useState } from 'react'
import { CalendarPlus, ChevronDown, ChevronRight } from 'lucide-react'
import { Button } from '@/shared/components/ui'
import { formatDate } from '@/shared/utils'
import { MeetingLocation } from './MeetingLocation'
import { canSchedule, groupReviewSchedules, scheduleBlockedReason } from '../utils/reviewScheduleGroups'
import type { MyExaminerAssignment } from '../types'

interface ReviewScheduleGroupsProps {
  assignments: MyExaminerAssignment[]
  /** Chỉ xếp lịch qua "Xếp lịch chung" (không xếp lịch riêng từng sinh viên) */
  onOpenCommonSchedule: () => void
}

const StudentRows: React.FC<{ students: MyExaminerAssignment[] }> = ({ students }) => (
  <ul className="divide-y divide-slate-100 border-t border-slate-100">
    {students.map((s) => {
      const reason = scheduleBlockedReason(s)
      return (
        <li key={s.examinerAssignmentPublicId} className="px-4 py-2 text-xs">
          <span className="font-bold text-slate-900">{s.studentName}</span>{' '}
          <span className="font-mono text-slate-500">{s.studentCode}</span>
          {reason && <div className="text-[11px] text-slate-400">{reason}</div>}
        </li>
      )
    })}
  </ul>
)

/** "Ca hẹn phản biện": mỗi lịch (ngày, giờ, địa điểm) là 1 thẻ, mở ra xem danh sách sinh viên */
export const ReviewScheduleGroups: React.FC<ReviewScheduleGroupsProps> = ({
  assignments,
  onOpenCommonSchedule,
}) => {
  const { groups, unscheduled } = groupReviewSchedules(assignments)
  const [openKeys, setOpenKeys] = useState<Set<string>>(new Set())
  const hasSchedulable = assignments.some(canSchedule)

  const toggle = (key: string) =>
    setOpenKeys((previous) => {
      const next = new Set(previous)
      if (next.has(key)) next.delete(key)
      else next.add(key)
      return next
    })

  const header = (key: string, title: React.ReactNode, count: number) => (
    <button
      type="button"
      onClick={() => toggle(key)}
      aria-expanded={openKeys.has(key)}
      className="w-full px-4 py-3 flex items-center justify-between gap-3 text-left text-xs cursor-pointer hover:bg-slate-50"
    >
      <span className="flex items-center gap-2 min-w-0">
        {openKeys.has(key) ? (
          <ChevronDown className="w-4 h-4 text-slate-400 shrink-0" />
        ) : (
          <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
        )}
        {title}
      </span>
      <span className="font-bold text-slate-600 shrink-0">{count} SV</span>
    </button>
  )

  return (
    <div className="bg-white border border-slate-200/90 rounded-2xl shadow-xs overflow-hidden">
      <div className="px-4 py-3 border-b border-slate-100 bg-slate-50/70 flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-xs font-extrabold text-slate-900">Lịch phản biện của tôi</h3>
        <div className="flex items-center gap-2">
          {!hasSchedulable && (
            <span className="text-[11px] text-slate-400">Hiện không có sinh viên nào xếp được lịch</span>
          )}
          <Button
            type="button"
            size="sm"
            disabled={!hasSchedulable}
            onClick={onOpenCommonSchedule}
            className="text-xs inline-flex items-center gap-1.5"
          >
            <CalendarPlus className="w-3.5 h-3.5" /> Xếp lịch chung
          </Button>
        </div>
      </div>

      <div className="divide-y divide-slate-100">
        {groups.map((group) => (
          <div key={group.key}>
            {header(
              group.key,
              <span className="font-bold text-slate-900">
                {formatDate(group.date, 'short')}, {group.startTime}
                {group.endTime ? `–${group.endTime}` : ''}
                <span className="font-normal text-slate-500">
                  {' · '}
                  <MeetingLocation location={group.location} fallback="Chưa xếp phòng" />
                </span>
              </span>,
              group.students.length,
            )}
            {openKeys.has(group.key) && (
              <StudentRows students={group.students} />
            )}
          </div>
        ))}

        {unscheduled.length > 0 && (
          <div>
            {header(
              'unscheduled',
              <span className="font-bold text-amber-700">Chưa có lịch</span>,
              unscheduled.length,
            )}
            {openKeys.has('unscheduled') && (
              <StudentRows students={unscheduled} />
            )}
          </div>
        )}
      </div>
    </div>
  )
}

export default ReviewScheduleGroups
