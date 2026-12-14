import type { LucideIcon } from 'lucide-react'
import {
  Award,
  ChartColumn,
  ClipboardCheck,
  ClipboardList,
  FileCheck2,
  FileText,
  FolderArchive,
  FolderGit2,
  ShieldCheck,
  UserPlus,
} from 'lucide-react'

export type LecturerNavBadgeKey =
  | 'topicAssignmentGroup'
  | 'supervisorRequests'
  | 'topicProposals'
  | 'reports'
  | 'reviewGroup'
  | 'reviewOutlines'
  | 'defenseGroup'

export interface LecturerSubNavItem {
  to: string
  label: string
  icon: LucideIcon
  badgeKey?: LecturerNavBadgeKey
  end?: boolean
}

export interface LecturerNavItem {
  to: string
  label: string
  icon: LucideIcon
  end?: boolean
  badgeKey?: LecturerNavBadgeKey
  /** Menu con dạng accordion trên sidebar */
  children?: LecturerSubNavItem[]
  /**
   * Các màn hình được gộp thành tab trong một trang (sidebar chỉ hiện mục cha).
   * URL tab = `${to}/<tab>`, ví dụ '/lecturer/topic-assignment/supervisor-requests'.
   */
  tabs?: LecturerSubNavItem[]
}

export const lecturerNavItems: LecturerNavItem[] = [
  {
    to: '/lecturer/topic-assignment',
    label: 'Hướng dẫn',
    icon: ClipboardList,
    badgeKey: 'topicAssignmentGroup',
    tabs: [
      {
        to: '/lecturer/topic-assignment/supervisor-requests',
        label: 'Duyệt đơn đăng ký HD',
        icon: UserPlus,
        badgeKey: 'supervisorRequests',
      },
      {
        to: '/lecturer/topic-assignment/topic-proposals',
        label: 'Duyệt tên đề tài',
        icon: FileText,
        badgeKey: 'topicProposals',
      },
      {
        to: '/lecturer/topic-assignment/report-check',
        label: 'Kiểm tra báo cáo',
        icon: ShieldCheck,
        badgeKey: 'reports',
      },
      {
        to: '/lecturer/topic-assignment/guiding-evaluation',
        label: 'Đánh giá hướng dẫn',
        icon: ClipboardCheck,
      },
    ],
  },
  {
    // Duyệt đề cương: có tab chọn vai trò GVHD (góp ý) / GVNX (thẩm định) ngay trên trang
    to: '/lecturer/review',
    label: 'Review',
    icon: FolderGit2,
    badgeKey: 'reviewGroup',
    tabs: [
      {
        to: '/lecturer/review/outline-review',
        label: 'Duyệt đề cương',
        icon: FileCheck2,
        badgeKey: 'reviewOutlines',
      },
    ],
  },
  {
    to: '/lecturer/defense-group',
    label: 'Bảo vệ đồ án',
    icon: Award,
    badgeKey: 'defenseGroup',
    children: [
      {
        to: '/lecturer/defense',
        label: 'Lịch bảo vệ & phản biện',
        icon: FileText,
        end: true,
      },
      {
        to: '/lecturer/defense/councils',
        label: 'Hội đồng bảo vệ',
        icon: ShieldCheck,
      },
    ],
  },
  {
    to: '/lecturer/templates',
    label: 'Tài liệu mẫu',
    icon: FolderArchive,
  },
  {
    to: '/lecturer/workload',
    label: 'Thống kê giờ của tôi',
    icon: ChartColumn,
  },
]
