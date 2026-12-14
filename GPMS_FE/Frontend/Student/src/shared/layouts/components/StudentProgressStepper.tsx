import React from 'react'
import { useStudentTimeline } from '@/features/progress_timeline'

/** Tên giai đoạn dùng khi chưa tải xong (hoặc lỗi) dữ liệu lộ trình từ BE. */
const FALLBACK_TITLES = [
  'Đăng ký giảng viên hướng dẫn',
  'Làm đề cương',
  'Làm đồ án',
  'Phản biện',
  'Bảo vệ đồ án',
] as const

export const StudentProgressStepper: React.FC = () => {
  const { data } = useStudentTimeline()

  const titles = data?.stages.length ? data.stages.map((stage) => stage.title) : FALLBACK_TITLES
  // Chưa có dữ liệu thì không tô giai đoạn nào
  const currentStageIndex = data ? data.currentStageIndex : -1

  return (
    <div
      id="regStepper"
      className="bg-[#F1F5F9] px-4 sm:px-6 py-2 border-b border-slate-200/70 select-none cursor-default"
    >
      <div className="w-full overflow-x-auto">
        <div className="flex items-center min-w-[560px] gap-4 sm:gap-6 px-1 pointer-events-none select-none">
          {titles.map((title, index) => {
            const isDone = index < currentStageIndex
            const isActive = index === currentStageIndex

            const textCls = isActive
              ? 'text-[#1565C0] font-bold'
              : isDone
                ? 'text-slate-800 font-semibold'
                : 'text-slate-600 font-semibold'

            const barCls = isDone || isActive ? 'bg-[#1565C0]' : 'bg-slate-300/90'

            return (
              <div key={title} className="flex-1 text-center min-w-0 cursor-default">
                <div className="block">
                  <span
                    className={`block text-[12px] sm:text-[12.5px] ${textCls} truncate leading-tight`}
                  >
                    {title}
                  </span>
                  <span className={`block h-[2.5px] w-full rounded-full ${barCls} mt-1.5`} />
                </div>
              </div>
            )
          })}
        </div>
      </div>
    </div>
  )
}

export default StudentProgressStepper
