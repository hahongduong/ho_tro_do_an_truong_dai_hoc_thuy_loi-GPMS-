import type { LucideIcon } from 'lucide-react'
import type { UserRole } from '@/features/auth'
import {
  DEPARTMENT_LECTURER_BASE_PATH,
  lecturerNavItems,
  rebaseLecturerPath,
  type LecturerNavBadgeKey,
} from '@/features/lecturer'
import {
  GraduationCap,
  Users,
  UserCheck,
  UserPlus,
  MessageSquareText,
  Award,
  CalendarRange,
  SlidersHorizontal,
  FolderArchive,
  ChartColumn,
} from 'lucide-react'

export interface DepartmentSubNavItem {
  to: string
  label: string
  icon: LucideIcon
  roles?: UserRole[]
  end?: boolean
  /** Huy hiệu số việc chờ xử lý (chỉ dùng cho nhóm chức năng giảng viên) */
  badgeKey?: LecturerNavBadgeKey
}

export interface DepartmentNavItem {
  to: string
  label: string
  icon: LucideIcon
  end?: boolean
  children?: DepartmentSubNavItem[]
  /** Màn hình gộp thành tab (chỉ dùng cho breadcrumb, sidebar không hiện) */
  tabs?: DepartmentSubNavItem[]
  roles?: UserRole[]
  badgeKey?: LecturerNavBadgeKey
}

export const departmentNavItems: DepartmentNavItem[] = [
  {
    to: '/department/student-management',
    label: 'Quản lý sinh viên làm đồ án',
    icon: GraduationCap,
  },
  {
    to: '/department/teachers',
    label: 'Quản lý giáo viên',
    icon: Users,
    children: [
      {
        to: '/department/lecturer-management',
        label: 'Giảng viên',
        icon: UserCheck,
      },
      {
        to: '/department/supervisors',
        label: 'Hướng dẫn',
        icon: UserPlus,
      },
      {
        to: '/department/reviewers',
        label: 'Nhận xét đề cương',
        icon: MessageSquareText,
      },
    ],
  },
  {
    to: '/department/councils',
    label: 'Hội đồng bảo vệ',
    icon: Award,
    roles: ['ADMIN', 'HEAD_OF_MAJOR'],
  },
  {
    to: '/department/workload-statistic',
    label: 'Thống kê giờ GV',
    icon: ChartColumn,
    roles: ['ADMIN', 'HEAD_OF_MAJOR'],
  },
  {
    to: '/department/schedule',
    label: 'Kế hoạch & Tiến độ',
    icon: CalendarRange,
  },
  {
    to: '/department/grading-config',
    label: 'Cấu hình điểm',
    icon: SlidersHorizontal,
  },
  {
    to: '/department/documents-management',
    label: 'Tài liệu & Biểu mẫu',
    icon: FolderArchive,
  },
]

/** Tiêu đề nhóm menu chức năng giảng viên đặt bên dưới sidebar TBM */
export const DEPARTMENT_LECTURER_SECTION_LABEL = 'Chức năng giảng viên'

/**
 * Menu chức năng giảng viên trong màn TBM: lấy nguyên menu của Cổng Giảng viên,
 * chỉ đổi gốc URL '/lecturer/...' → '/department/lecturer/...'. Thêm/sửa menu giảng viên
 * ở lecturerNav.config.ts là bên TBM tự cập nhật theo. Chỉ hiện cho trưởng bộ môn.
 * Bỏ mục "Tài liệu mẫu" vì menu TBM đã có "Tài liệu & Biểu mẫu".
 */
const EXCLUDED_LECTURER_PATHS = ['/lecturer/templates']

export const departmentLecturerNavItems: DepartmentNavItem[] = lecturerNavItems
  .filter((item) => !EXCLUDED_LECTURER_PATHS.includes(item.to))
  .map((item) => ({
  to: rebaseLecturerPath(item.to, DEPARTMENT_LECTURER_BASE_PATH),
  label: item.label,
  icon: item.icon,
  end: item.end,
  badgeKey: item.badgeKey,
  roles: ['HEAD_OF_MAJOR'],
  children: item.children?.map((child) => ({
    to: rebaseLecturerPath(child.to, DEPARTMENT_LECTURER_BASE_PATH),
    label: child.label,
    icon: child.icon,
    end: child.end,
    badgeKey: child.badgeKey,
  })),
  tabs: item.tabs?.map((tab) => ({
    to: rebaseLecturerPath(tab.to, DEPARTMENT_LECTURER_BASE_PATH),
    label: tab.label,
    icon: tab.icon,
    badgeKey: tab.badgeKey,
  })),
}))
