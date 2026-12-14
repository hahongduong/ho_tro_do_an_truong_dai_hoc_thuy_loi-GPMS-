import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query'
import { workloadStatisticKeys } from '@/features/lecturer'
import { toast } from '@/shared/components/feedback/toast.store'
import { saveBlob } from '@/shared/utils/download'
import { departmentWorkloadService } from '../services/departmentWorkload.service'
import type { DepartmentWorkloadParams } from '../types'

/** Thống kê giờ của giáo viên trong khoa / theo ngành sinh viên */
export function useDepartmentWorkload(params: DepartmentWorkloadParams) {
  return useQuery({
    queryKey: [...workloadStatisticKeys.all, 'department', params.semesterId, params.majorId ?? ''] as const,
    queryFn: () => departmentWorkloadService.getWorkload(params),
    enabled: Boolean(params.semesterId),
    placeholderData: keepPreviousData,
  })
}

/** Tải file Excel thống kê */
export function useExportDepartmentWorkload() {
  return useMutation({
    mutationFn: departmentWorkloadService.exportWorkload,
    onSuccess: (file) => {
      saveBlob(file)
      toast.success(`Đã tải xuống ${file.filename}`)
    },
  })
}
