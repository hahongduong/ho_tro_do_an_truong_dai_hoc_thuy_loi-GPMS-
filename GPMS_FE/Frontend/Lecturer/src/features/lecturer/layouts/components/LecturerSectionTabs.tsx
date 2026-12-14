import { createContext, useContext } from 'react'
import { NavLink } from 'react-router-dom'
import type { LucideIcon } from 'lucide-react'
import { cn } from '@/shared/utils/cn'

export interface LecturerSectionTab {
  /** URL đầy đủ của tab (đã đổi gốc theo portal đang dùng) */
  to: string
  label: string
  icon: LucideIcon
  /** Số việc chờ xử lý, 0 thì không hiện */
  badgeCount: number
}

/** Danh sách tab do trang khung (LecturerSectionTabsPage) cung cấp cho page con */
export const LecturerSectionTabsContext = createContext<LecturerSectionTab[]>([])

/**
 * Thanh tab chuyển giữa các màn hình đã gộp (VD Hướng dẫn: Duyệt đơn / Duyệt tên đề tài / Duyệt đề cương).
 * Page đặt component này ngay cạnh ô chọn năm học, học kỳ. Page render ngoài trang khung
 * (VD trong test) thì không có tab nào → không hiển thị gì.
 */
export function LecturerSectionTabs({ className }: { className?: string }) {
  const tabs = useContext(LecturerSectionTabsContext)

  // Nhóm chỉ có 1 màn hình (VD Review) thì không cần thanh tab
  if (tabs.length <= 1) return null

  return (
    <nav
      aria-label="Chuyển màn hình"
      className={cn(
        // Hàng trên cùng của page là @container: rộng < 1400px (VD đang mở sidebar) thì thanh tab
        // xuống dòng riêng ở cuối, nhường chỗ cạnh ô học kỳ cho ô thời hạn; đủ rộng thì về đúng vị trí
        'order-last @min-[1400px]:order-none',
        'inline-flex h-9 max-w-full shrink-0 items-center gap-1 overflow-x-auto rounded-lg border border-slate-200/90 bg-slate-100 p-1',
        className,
      )}
    >
      {tabs.map((tab) => {
        const Icon = tab.icon
        return (
          <NavLink
            key={tab.to}
            to={tab.to}
            className={({ isActive }) =>
              cn(
                'flex h-full shrink-0 items-center gap-1.5 whitespace-nowrap rounded-md px-3 text-[13px] transition-colors',
                isActive
                  ? 'bg-white font-bold text-blue-700 shadow-xs'
                  : 'font-medium text-slate-600 hover:bg-white/70 hover:text-slate-900',
              )
            }
          >
            <Icon size={15} className="shrink-0" />
            <span>{tab.label}</span>
            {tab.badgeCount > 0 && (
              <span className="rounded-full bg-rose-500 px-1.5 py-0.5 text-[10.5px] font-bold leading-none text-white">
                {tab.badgeCount}
              </span>
            )}
          </NavLink>
        )
      })}
    </nav>
  )
}
