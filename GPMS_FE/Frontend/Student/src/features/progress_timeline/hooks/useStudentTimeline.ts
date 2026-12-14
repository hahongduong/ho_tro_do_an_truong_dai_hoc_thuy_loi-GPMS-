import { useQuery } from '@tanstack/react-query'
import { timelineService } from '../services/timeline.service'

/** Giai đoạn chuyển theo ngày nên chỉ cần tải lại vài phút một lần. */
const REFRESH_MS = 5 * 60_000

export const studentTimelineKeys = {
  current: ['student-timeline', 'current'] as const,
}

export function useStudentTimeline() {
  return useQuery({
    queryKey: studentTimelineKeys.current,
    queryFn: timelineService.getCurrent,
    staleTime: REFRESH_MS,
    refetchInterval: REFRESH_MS,
  })
}
