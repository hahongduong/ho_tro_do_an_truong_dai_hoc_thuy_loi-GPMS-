import { Skeleton } from '@/shared/components/ui'
import { useSemesterRubrics } from '../hooks/useSemesterRubrics'
import type { RubricRole } from '../types'

interface CurrentRubricCardProps {
  role: RubricRole
  roleLabel: string
  semesterId?: string
  semesterLoading?: boolean
  onOpenRubric: (publicId: string) => void
}

/**
 * Thẻ "Rubric áp dụng cho học kỳ" (B1, chỉ xem).
 * Rubric của học kỳ do khoảng "Từ kỳ" – "Đến kỳ" của rubric quyết định nên không đổi tay ở đây.
 */
export function CurrentRubricCard({
  role,
  roleLabel,
  semesterId,
  semesterLoading = false,
}: CurrentRubricCardProps) {
  const rubricsQuery = useSemesterRubrics(semesterId)
  const assignment = rubricsQuery.data?.find((item) => item.role === role) ?? null

  // Đã có rubric áp dụng → ẩn khối này (chỉ hiện cảnh báo khi học kỳ chưa có rubric)
  if (semesterId && !rubricsQuery.isPending && !rubricsQuery.isError && assignment?.templatePublicId) {
    return null
  }

  return (
    <section
      aria-label="Rubric áp dụng cho học kỳ"
      className="flex flex-wrap items-center gap-3"
    >
      {!semesterId ? (
        semesterLoading ? (
          <Skeleton className="h-5 w-64" />
        ) : (
          <p className="text-[13px] text-slate-500">Chưa có học kỳ nào.</p>
        )
      ) : rubricsQuery.isPending ? (
        <Skeleton className="h-5 w-64" />
      ) : rubricsQuery.isError ? (
        // Toast lỗi interceptor đã hiện
        <p className="text-[13px] font-semibold text-slate-500">Không tải được rubric của học kỳ.</p>
      ) : (
        <p className="text-[13.5px] font-semibold text-amber-700">
          Học kỳ này chưa có rubric {roleLabel}. Hãy áp dụng một rubric có khoảng kỳ chứa học kỳ này.
        </p>
      )}
    </section>
  )
}
