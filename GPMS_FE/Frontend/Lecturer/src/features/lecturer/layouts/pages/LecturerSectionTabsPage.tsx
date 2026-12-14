import { Outlet } from 'react-router-dom'
import { lecturerNavItems } from '../components/lecturerNav.config'
import {
  LecturerSectionTabsContext,
  type LecturerSectionTab,
} from '../components/LecturerSectionTabs'
import { rebaseLecturerPath, useLecturerBasePath } from '../hooks/useLecturerBasePath'
import { useLecturerNavBadges } from '../hooks/useLecturerNavBadges'

interface LecturerSectionTabsPageProps {
  /** Đường dẫn mục menu cha trong lecturerNav.config.ts, ví dụ '/lecturer/topic-assignment' */
  section: string
}

/**
 * Trang khung gộp nhiều màn hình giảng viên thành tab (VD "Hướng dẫn", "Review").
 * Danh sách tab lấy từ `tabs` của mục menu tương ứng; nội dung tab là route con (<Outlet />),
 * nên mỗi tab vẫn là một page lazy riêng và có URL riêng (bookmark, nút Back vẫn đúng).
 * Thanh tab do từng page tự vẽ bằng <LecturerSectionTabs /> ngay cạnh ô chọn học kỳ.
 */
export default function LecturerSectionTabsPage({ section }: LecturerSectionTabsPageProps) {
  const basePath = useLecturerBasePath()
  const getBadgeCount = useLecturerNavBadges()

  const tabs: LecturerSectionTab[] = (
    lecturerNavItems.find((item) => item.to === section)?.tabs ?? []
  ).map((tab) => ({
    to: rebaseLecturerPath(tab.to, basePath),
    label: tab.label,
    icon: tab.icon,
    badgeCount: getBadgeCount(tab.badgeKey),
  }))

  return (
    <LecturerSectionTabsContext.Provider value={tabs}>
      <Outlet />
    </LecturerSectionTabsContext.Provider>
  )
}
