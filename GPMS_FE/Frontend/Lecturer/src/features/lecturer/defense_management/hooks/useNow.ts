import { useEffect, useState } from 'react'

/** Thời điểm hiện tại, tự cập nhật theo chu kỳ (mặc định 1 phút) để trạng thái theo giờ tự đổi */
export function useNow(intervalMs = 60_000): Date {
  const [now, setNow] = useState(() => new Date())
  useEffect(() => {
    const id = window.setInterval(() => setNow(new Date()), intervalMs)
    return () => window.clearInterval(id)
  }, [intervalMs])
  return now
}
