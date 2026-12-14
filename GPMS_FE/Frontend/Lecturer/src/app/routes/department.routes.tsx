import { lazy } from 'react'
import { Navigate, type RouteObject } from 'react-router-dom'
import { ProtectedRoute } from '@/features/auth'
import { DepartmentLayout } from '@/features/department'
import { DEPARTMENT_LECTURER_BASE_PATH } from '@/features/lecturer'
import { createLecturerFeatureRoutes } from './lecturer.routes'
import { withSuspense } from './withSuspense'

const StudentManagementPage = lazy(
  () => import('@/features/department/student_management/pages/StudentManagementPage'),
)
const LecturerManagementPage = lazy(
  () => import('@/features/department/lecturer_management/pages/LecturerManagementPage'),
)
const SupervisorAssignmentPage = lazy(
  () => import('@/features/department/lecturer_management/pages/SupervisorAssignmentPage'),
)
const ReviewerAssignmentPage = lazy(
  () => import('@/features/department/lecturer_management/pages/ReviewerAssignmentPage'),
)
const ScheduleManagementPage = lazy(
  () => import('@/features/department/schedule_management/pages/ScheduleManagementPage'),
)
const TemplateManagementPage = lazy(
  () => import('@/features/department/template_management/pages/TemplateManagementPage'),
)
const DefenseCouncilPage = lazy(
  () => import('@/features/department/council_management/pages/DefenseCouncilPage'),
)
const GradingConfigPage = lazy(
  () => import('@/features/department/score_management/pages/GradingConfigPage'),
)
const WorkloadStatisticPage = lazy(
  () => import('@/features/department/workload_statistic/pages/WorkloadStatisticPage'),
)
const DepartmentProfilePage = lazy(
  () => import('@/features/department/profile_management/pages/DepartmentProfilePage'),
)

export const departmentRoutes: RouteObject = {
  path: 'department',
  element: <DepartmentLayout />,
  children: [
    {
      // Trưởng bộ môn không có Dashboard → /department chuyển sang trang đầu tiên của menu
      index: true,
      element: <Navigate to="/department/student-management" replace />,
    },
    { path: 'student-management', element: withSuspense(<StudentManagementPage />) },
    // 3 Trang quản lý giáo viên:
    // 1. Giảng viên (Danh sách khả dụng để phân công GVHD)
    { path: 'teachers', element: <Navigate to="/department/lecturer-management" replace /> },
    { path: 'lecturer-management', element: withSuspense(<LecturerManagementPage />) },
    // 2. Giáo viên Hướng dẫn (GVHD trong học kỳ, chỉ tiêu, sinh viên nhận)
    { path: 'supervisors', element: withSuspense(<SupervisorAssignmentPage />) },
    // 3. Giáo viên Nhận xét (GVPB đề cương, danh sách đề tài & phân công)
    { path: 'reviewers', element: withSuspense(<ReviewerAssignmentPage />) },
    // Kế hoạch & Tiến độ đồ án (Trưởng bộ môn cấu hình Deadline)
    { path: 'schedule', element: withSuspense(<ScheduleManagementPage />) },
    // Quản lý Hội đồng bảo vệ
    { path: 'councils', element: withSuspense(<DefenseCouncilPage />) },
    // Thống kê giờ giáo viên (cả khoa / theo ngành sinh viên)
    { path: 'workload-statistic', element: withSuspense(<WorkloadStatisticPage />) },
    // Tài liệu & Biểu mẫu (giao diện demo, chưa nối API)
    { path: 'documents-management', element: withSuspense(<TemplateManagementPage />) },
    // Cấu hình điểm / Kho rubric (giao diện demo, chưa nối API)
    { path: 'grading-config', element: withSuspense(<GradingConfigPage />) },
    // Thông tin cá nhân (mở từ menu tài khoản trên header)
    { path: 'profile', element: withSuspense(<DepartmentProfilePage />) },
    // Chức năng giảng viên dùng ngay trong màn TBM (TBM cũng là giảng viên).
    // Chỉ trưởng bộ môn được vào; ADMIN vào /department không có các mục này.
    {
      path: 'lecturer',
      element: <ProtectedRoute allowedRoles={['HEAD_OF_MAJOR']} />,
      children: createLecturerFeatureRoutes(DEPARTMENT_LECTURER_BASE_PATH),
    },
  ],
}

export default departmentRoutes
