import React from 'react'
import { Navigate, useParams } from 'react-router-dom'
import { useLecturerBasePath } from '@/features/lecturer/layouts'
import { Skeleton } from '@/shared/components/ui'
import { useMyExaminerAssignments } from '../hooks/useExaminerReview'

/**
 * Link cũ của màn "Đánh giá phản biện" kèm mã suất phản biện:
 * mở tab Phản biện của đúng Hội đồng; không tìm thấy thì về danh sách Hội đồng.
 */
export const ReviewRedirectPage: React.FC = () => {
  const { examinerAssignmentPublicId } = useParams<{ examinerAssignmentPublicId: string }>()
  const { data: assignments, isPending } = useMyExaminerAssignments()
  const basePath = useLecturerBasePath()

  if (isPending) {
    return <Skeleton className="h-40 w-full rounded-2xl" />
  }

  const assignment = assignments?.find(
    (a) => a.examinerAssignmentPublicId === examinerAssignmentPublicId,
  )

  return (
    <Navigate
      to={
        assignment
          ? `${basePath}/defense/councils/${assignment.councilPublicId}?tab=review&sv=${assignment.examinerAssignmentPublicId}`
          : `${basePath}/defense/councils`
      }
      replace
    />
  )
}

export default ReviewRedirectPage
