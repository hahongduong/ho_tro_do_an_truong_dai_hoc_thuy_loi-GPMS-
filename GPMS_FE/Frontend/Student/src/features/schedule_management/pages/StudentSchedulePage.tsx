import { useEffect, useState } from 'react'
import { ScheduleCalendar } from '../components/ScheduleCalendar'
import { useScheduleManagement } from '../hooks/useScheduleManagement'

const TICK_MS = 60_000

/** Trang Lịch bảo vệ: chỉ hiển thị lịch phản biện / bảo vệ, không hiện các mốc tiến trình đồ án. */
export default function StudentSchedulePage() {
  const schedule = useScheduleManagement()

  // Giờ hiện tại, cập nhật mỗi phút để cột Trạng thái (Sắp tới / Đã qua) tự đổi
  const [nowMs, setNowMs] = useState<number>(() => Date.now())
  useEffect(() => {
    const timer = window.setInterval(() => setNowMs(Date.now()), TICK_MS)
    return () => window.clearInterval(timer)
  }, [])

  return (
    <div className="max-w-7xl w-full mx-auto space-y-6">
      <ScheduleCalendar
        schedules={schedule.schedules}
        nowMs={nowMs}
        isLoading={schedule.isLoading}
        isError={schedule.isError}
      />
    </div>
  )
}
