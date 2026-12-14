import { useQuery } from '@tanstack/react-query'
import { workloadStatisticService } from '../services/workloadStatistic.service'

export const workloadStatisticKeys = {
  all: ['workload-statistic'] as const,
  mine: (semesterId: string) => [...workloadStatisticKeys.all, 'me', semesterId] as const,
}

/** Giờ đồ án của giáo viên đang đăng nhập trong học kỳ */
export function useMyWorkload(semesterId: string) {
  return useQuery({
    queryKey: workloadStatisticKeys.mine(semesterId),
    queryFn: () => workloadStatisticService.getMyWorkload(semesterId),
    enabled: Boolean(semesterId),
  })
}
