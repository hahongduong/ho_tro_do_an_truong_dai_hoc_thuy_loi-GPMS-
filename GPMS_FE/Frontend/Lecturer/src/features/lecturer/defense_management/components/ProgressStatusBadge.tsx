import React from 'react'
import { CheckCircle2, CircleDot, Clock3, Hourglass } from 'lucide-react'
import { cn } from '@/shared/utils/cn'
import { PROGRESS_LABEL, type ProgressStatus } from '../utils/progressStatus'

const STYLE: Record<ProgressStatus, { className: string; icon: React.ElementType }> = {
  upcoming: { className: 'bg-slate-100 text-slate-600 border-slate-200', icon: Clock3 },
  ongoing: { className: 'bg-blue-50 text-[#1565C0] border-blue-200', icon: CircleDot },
  awaiting: { className: 'bg-amber-50 text-amber-800 border-amber-200', icon: Hourglass },
  completed: { className: 'bg-emerald-50 text-emerald-700 border-emerald-200', icon: CheckCircle2 },
}

/** Badge trạng thái Hội đồng / ca bảo vệ: Chưa bắt đầu · Đang diễn ra · Chờ chốt ca · Đã hoàn thành */
export const ProgressStatusBadge: React.FC<{ status: ProgressStatus; className?: string }> = ({
  status,
  className,
}) => {
  const { className: tone, icon: Icon } = STYLE[status]
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-bold border whitespace-nowrap',
        tone,
        className,
      )}
    >
      <Icon className={cn('w-3.5 h-3.5', status === 'ongoing' && 'animate-pulse')} />
      {PROGRESS_LABEL[status]}
    </span>
  )
}
