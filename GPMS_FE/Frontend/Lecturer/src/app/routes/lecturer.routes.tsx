import { lazy } from 'react'
import { Navigate } from 'react-router-dom'
import type { RouteObject } from 'react-router-dom'
import { LECTURER_BASE_PATH, LecturerLayout } from '@/features/lecturer'
import { withSuspense } from './withSuspense'

// Trang khung có tab, gộp nhiều màn hình của một nhóm menu
const LecturerSectionTabsPage = lazy(
  () => import('@/features/lecturer/layouts/pages/LecturerSectionTabsPage'),
)
// Page nạp bằng lazy() → mỗi page là một chunk riêng, chỉ tải khi vào URL đó
const SupervisorRequestsPage = lazy(
  () =>
    import(
      '@/features/lecturer/supervisor_registration/pages/SupervisorRequestsPage'
    ),
)
const TopicProposalsPage = lazy(
  () => import('@/features/lecturer/topic_proposal/pages/TopicProposalsPage'),
)
const OutlineReviewPage = lazy(
  () => import('@/features/lecturer/outline_review/pages/OutlineReviewPage'),
)
const ReportCheckPage = lazy(
  () => import('@/features/lecturer/report_check/pages/ReportCheckPage'),
)
const GuidingEvaluationPage = lazy(
  () =>
    import(
      '@/features/lecturer/guiding_evaluation/pages/GuidingEvaluationPage'
    ),
)
const ThesisDefensePage = lazy(
  () =>
    import('@/features/lecturer/defense_management/pages/ThesisDefensePage'),
)
const DefenseCouncilPage = lazy(
  () =>
    import('@/features/lecturer/defense_management/pages/DefenseCouncilPage'),
)
const CouncilExaminerPage = lazy(
  () =>
    import('@/features/lecturer/defense_management/pages/CouncilExaminerPage'),
)
const ReviewRedirectPage = lazy(
  () =>
    import('@/features/lecturer/defense_management/pages/ReviewRedirectPage'),
)
const LecturerTemplatesPage = lazy(
  () =>
    import(
      '@/features/lecturer/template_management/pages/LecturerTemplatesPage'
    ),
)
const MyWorkloadPage = lazy(
  () => import('@/features/lecturer/workload_statistic/pages/MyWorkloadPage'),
)
const LecturerProfilePage = lazy(
  () =>
    import(
      '@/features/lecturer/profile_management/pages/LecturerProfilePage'
    ),
)

/**
 * Các trang chức năng giảng viên. Dùng chung cho 2 nơi:
 * - Cổng Giảng viên: basePath = '/lecturer'
 * - Cổng Trưởng bộ môn: basePath = '/department/lecturer' (TBM cũng là giảng viên)
 */
export function createLecturerFeatureRoutes(basePath: string): RouteObject[] {
  const topicAssignment = `${basePath}/topic-assignment`

  return [
    {
      // Giảng viên không có trang Tổng quan → chuyển sang tab đầu tiên của menu
      index: true,
      element: <Navigate to={`${topicAssignment}/supervisor-requests`} replace />,
    },
    {
      // "Hướng dẫn": việc của GVHD, 4 màn hình gộp thành tab
      path: 'topic-assignment',
      element: withSuspense(<LecturerSectionTabsPage section="/lecturer/topic-assignment" />),
      children: [
        { index: true, element: <Navigate to="supervisor-requests" replace /> },
        { path: 'supervisor-requests', element: withSuspense(<SupervisorRequestsPage />) },
        { path: 'topic-proposals', element: withSuspense(<TopicProposalsPage />) },
        { path: 'report-check', element: withSuspense(<ReportCheckPage />) },
        { path: 'guiding-evaluation', element: withSuspense(<GuidingEvaluationPage />) },
      ],
    },
    {
      // "Review": Duyệt đề cương (tab vai trò GVHD góp ý / GVNX thẩm định nằm trên trang)
      path: 'review',
      element: withSuspense(<LecturerSectionTabsPage section="/lecturer/review" />),
      children: [
        { index: true, element: <Navigate to="outline-review" replace /> },
        { path: 'outline-review', element: withSuspense(<OutlineReviewPage />) },
      ],
    },
    // URL cũ (trước khi gộp tab / sắp lại menu) → chuyển sang tab tương ứng để link/bookmark cũ vẫn chạy
    ...(
      [
        ['supervisor-requests', `${topicAssignment}/supervisor-requests`],
        ['topic-proposals', `${topicAssignment}/topic-proposals`],
        ['outline-review', `${basePath}/review/outline-review`],
        ['topic-assignment/outline-review', `${basePath}/review/outline-review`],
        ['report-check', `${topicAssignment}/report-check`],
        ['guiding-evaluation', `${topicAssignment}/guiding-evaluation`],
        ['progress-tracking', `${topicAssignment}/guiding-evaluation`],
        ['guiding-scores', `${topicAssignment}/guiding-evaluation`],
        ['thesis-execution', `${topicAssignment}/report-check`],
        ['thesis-execution/report-check', `${topicAssignment}/report-check`],
        ['thesis-execution/guiding-evaluation', `${topicAssignment}/guiding-evaluation`],
      ] as const
    ).map(([path, to]) => ({ path, element: <Navigate to={to} replace /> })),
    {
      path: 'defense',
      element: withSuspense(<ThesisDefensePage />),
    },
    {
      path: 'defense/councils',
      element: withSuspense(<DefenseCouncilPage />),
    },
    {
      path: 'defense/councils/:councilPublicId',
      element: withSuspense(<CouncilExaminerPage />),
    },
    {
      // Màn "Đánh giá phản biện" đã chuyển thành tab Phản biện trong Hội đồng
      path: 'defense/reviews',
      element: <Navigate to={`${basePath}/defense/councils`} replace />,
    },
    {
      path: 'defense/reviews/:examinerAssignmentPublicId',
      element: withSuspense(<ReviewRedirectPage />),
    },
    {
      path: 'templates',
      element: withSuspense(<LecturerTemplatesPage />),
    },
    {
      // Thống kê giờ đồ án của chính giáo viên
      path: 'workload',
      element: withSuspense(<MyWorkloadPage />),
    },
  ]
}

export const lecturerRoutes: RouteObject = {
  path: 'lecturer',
  element: <LecturerLayout />,
  children: [
    ...createLecturerFeatureRoutes(LECTURER_BASE_PATH),
    {
      path: 'profile',
      element: withSuspense(<LecturerProfilePage />),
    },
  ],
}

export default lecturerRoutes
