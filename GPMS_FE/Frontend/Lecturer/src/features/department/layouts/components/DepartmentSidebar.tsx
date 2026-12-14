import React, { useState, useEffect, useMemo } from 'react'
import { NavLink, useLocation } from 'react-router-dom'
import {
  BookOpen,
  ChevronRight,
  PanelLeftClose,
  PanelLeftOpen,
  X,
} from 'lucide-react'
import { useMyInfo, type UserRole } from '@/features/auth'
import { useLecturerNavBadges } from '@/features/lecturer'
import {
  DEPARTMENT_LECTURER_SECTION_LABEL,
  departmentLecturerNavItems,
  departmentNavItems,
  type DepartmentNavItem,
} from './departmentNav.config'

interface DepartmentSidebarProps {
  collapsed: boolean
  onToggle: () => void
  mobileOpen?: boolean
  onMobileClose?: () => void
}

// Style chung theo readme.md/sidebar_specification.md
const ACTIVE_ITEM = 'bg-white/[0.18] text-white font-semibold shadow-xs'
const ACTIVE_BAR = 'absolute left-0 top-1/2 -translate-y-1/2 rounded-r bg-white shadow-[0_0_6px_rgba(255,255,255,0.5)]'
const BADGE = 'px-2 py-0.5 text-[10.5px] font-bold rounded-full bg-rose-500 text-white leading-none shrink-0 shadow-xs'

/** Lọc menu theo role người dùng (cả mục cha và mục con) */
function filterByRoles(items: DepartmentNavItem[], roles: UserRole[] | undefined): DepartmentNavItem[] {
  const allowed = (itemRoles?: UserRole[]) =>
    !itemRoles || Boolean(roles?.some((role) => itemRoles.includes(role)))
  return items
    .filter((item) => allowed(item.roles))
    .map((item) =>
      item.children ? { ...item, children: item.children.filter((child) => allowed(child.roles)) } : item,
    )
}

function isChildPathActive(item: DepartmentNavItem, pathname: string): boolean {
  return Boolean(
    item.children?.some(
      (child) => pathname === child.to || (!child.end && pathname.startsWith(`${child.to}/`)),
    ),
  )
}

/** Tìm nhóm accordion chứa trang hiện tại để tự mở */
function findActiveParent(pathname: string): DepartmentNavItem | undefined {
  return [...departmentNavItems, ...departmentLecturerNavItems].find((item) =>
    isChildPathActive(item, pathname),
  )
}

export const DepartmentSidebar: React.FC<DepartmentSidebarProps> = ({
  collapsed,
  onToggle,
  mobileOpen = false,
  onMobileClose,
}) => {
  const location = useLocation()
  const { data: user } = useMyInfo()

  const visibleNavItems = useMemo(() => filterByRoles(departmentNavItems, user?.roles), [user?.roles])
  // Nhóm chức năng giảng viên: chỉ trưởng bộ môn thấy (ADMIN vào màn TBM thì không)
  const visibleLecturerNavItems = useMemo(
    () => filterByRoles(departmentLecturerNavItems, user?.roles),
    [user?.roles],
  )

  // Số việc chờ xử lý của giảng viên (chỉ gọi API khi có nhóm chức năng giảng viên)
  const getBadgeCount = useLecturerNavBadges(visibleLecturerNavItems.length > 0)

  // Quản lý trạng thái mở/đóng của sub-menu Accordion (mặc định mở 'Quản lý giáo viên'
  // và nhóm chứa trang đang mở)
  const [openSubmenus, setOpenSubmenus] = useState<Record<string, boolean>>(() => {
    const initial: Record<string, boolean> = { '/department/teachers': true }
    const activeParent = findActiveParent(location.pathname)
    if (activeParent) initial[activeParent.to] = true
    return initial
  })
  const [prevPath, setPrevPath] = useState(location.pathname)

  // Đổi trang → tự mở nhóm chứa trang đó
  if (prevPath !== location.pathname) {
    setPrevPath(location.pathname)
    const activeParent = findActiveParent(location.pathname)
    if (activeParent && !openSubmenus[activeParent.to]) {
      setOpenSubmenus((prev) => ({ ...prev, [activeParent.to]: true }))
    }
  }

  // Lắng nghe phím tắt Ctrl + B / Cmd + B để thu gọn menu
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'b') {
        e.preventDefault()
        onToggle()
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [onToggle])

  const handleAccordionToggle = (key: string) => {
    // Nếu sidebar đang thu gọn, click vào accordion sẽ tự động mở rộng sidebar ra trước
    if (collapsed) {
      onToggle()
      setOpenSubmenus((prev) => ({ ...prev, [key]: true }))
      return
    }
    setOpenSubmenus((prev) => ({ ...prev, [key]: !prev[key] }))
  }

  const renderNavItem = (item: DepartmentNavItem) => {
    const Icon = item.icon
    const hasChildren = Boolean(item.children && item.children.length > 0)
    const isAccordionOpen = Boolean(openSubmenus[item.to])
    const badgeCount = getBadgeCount(item.badgeKey)

    // Kiểm tra xem mục con có đang active không
    const isChildActive = hasChildren && isChildPathActive(item, location.pathname)

    // Mục con đang hiện thì chỉ tô đậm mục con. Chỉ tô mục cha khi mục con bị ẩn
    // (sidebar thu gọn hoặc nhóm đang đóng), để người dùng vẫn biết mình đang ở nhóm nào
    const highlightParent = isChildActive && (collapsed || !isAccordionOpen)

    // 1. Mục Accordion đa cấp (Collapsible Sub-menu)
    if (hasChildren) {
      return (
        <div key={item.to} className="w-full">
          <button
            type="button"
            onClick={() => handleAccordionToggle(item.to)}
            title={collapsed ? item.label : undefined}
            className={`group relative h-10 rounded-lg flex items-center text-[13px] transition-all duration-150 cursor-pointer select-none ${collapsed
              ? 'w-11 mx-auto justify-center p-0'
              : 'w-full px-3 gap-3 justify-start'
              } ${highlightParent
                ? ACTIVE_ITEM
                : 'text-blue-100 font-medium hover:text-white hover:bg-white/10'
              }`}
          >
            {/* Thanh chỉ báo màu trắng nổi bật ở mép trái khi mục con active nhưng đang bị ẩn */}
            {highlightParent && <span className={`${ACTIVE_BAR} w-[3.5px] h-5`} />}

            <Icon className="w-[18px] h-[18px] shrink-0" />

            {/* Sidebar thu gọn: chấm đỏ báo có việc chờ xử lý */}
            {collapsed && badgeCount > 0 && (
              <span className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-rose-500 ring-2 ring-[#1565C0]" />
            )}

            {!collapsed && (
              <>
                {/* global.css đặt `button { font: inherit }` nên cỡ/độ đậm chữ phải đặt ở span, không đặt ở button */}
                <span className={`truncate flex-1 text-left leading-5 text-[13px] ${highlightParent ? 'font-semibold' : 'font-medium'}`}>
                  {item.label}
                </span>
                {badgeCount > 0 && <span className={BADGE}>{badgeCount}</span>}
                <ChevronRight
                  size={15}
                  className={`text-blue-200/70 shrink-0 transition-transform duration-200 ${isAccordionOpen ? 'rotate-90 text-white' : ''
                    }`}
                />
              </>
            )}
          </button>

          {/* Nhóm con (Sub-items với hiệu ứng max-height mượt mà) */}
          <div
            className={`overflow-hidden transition-all duration-200 ease-in-out ${!collapsed && isAccordionOpen
              ? 'max-h-48 opacity-100 pt-0.5'
              : 'max-h-0 opacity-0 py-0 pointer-events-none'
              }`}
          >
            <div className="pl-3 space-y-0.5">
              {item.children?.map((child) => {
                const ChildIcon = child.icon
                const childBadgeCount = getBadgeCount(child.badgeKey)
                return (
                  <NavLink
                    key={child.to}
                    to={child.to}
                    end={child.end}
                    onClick={() => onMobileClose?.()}
                    className={({ isActive }) =>
                      `relative h-9 w-full pl-6 pr-3 rounded-lg flex items-center gap-3 text-[12.5px] leading-5 transition-colors select-none ${isActive
                        ? ACTIVE_ITEM
                        : 'text-blue-200 font-medium hover:text-white hover:bg-white/10'
                      }`
                    }
                  >
                    {({ isActive }) => (
                      <>
                        {isActive && <span className={`${ACTIVE_BAR} w-[3px] h-4`} />}
                        <ChildIcon className="w-4 h-4 shrink-0" />
                        <span className="truncate text-left flex-1">
                          {child.label}
                        </span>
                        {childBadgeCount > 0 && <span className={BADGE}>{childBadgeCount}</span>}
                      </>
                    )}
                  </NavLink>
                )
              })}
            </div>
          </div>
        </div>
      )
    }

    // 2. Mục đơn (Single Nav Item)
    return (
      <NavLink
        key={item.to}
        to={item.to}
        end={item.end}
        onClick={() => onMobileClose?.()}
        title={collapsed ? item.label : undefined}
        className={({ isActive }) =>
          `group relative h-10 rounded-lg flex items-center text-[13px] transition-all duration-150 select-none ${collapsed
            ? 'w-11 mx-auto justify-center p-0'
            : 'w-full px-3 gap-3 justify-start'
          } ${isActive
            ? ACTIVE_ITEM
            : 'text-blue-100 font-medium hover:text-white hover:bg-white/10'
          }`
        }
      >
        {({ isActive }) => (
          <>
            {/* Thanh chỉ báo màu trắng nổi bật ở mép trái */}
            {isActive && <span className={`${ACTIVE_BAR} w-[3.5px] h-5`} />}

            <Icon className="w-[18px] h-[18px] shrink-0" />

            {/* Sidebar thu gọn: chấm đỏ báo có việc chờ xử lý */}
            {collapsed && badgeCount > 0 && (
              <span className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-rose-500 ring-2 ring-[#1565C0]" />
            )}

            {!collapsed && (
              <span className="truncate flex-1 text-left leading-5">
                {item.label}
              </span>
            )}
            {!collapsed && badgeCount > 0 && <span className={BADGE}>{badgeCount}</span>}
          </>
        )}
      </NavLink>
    )
  }

  return (
    <aside
      className={`fixed inset-y-0 left-0 z-40 bg-[#1565C0] border-r border-[#0D47A1] text-blue-100 font-['Inter',system-ui,-apple-system,sans-serif] flex flex-col select-none transition-all duration-[250ms] ease-[cubic-bezier(0.4,0,0.2,1)] shadow-xl ${collapsed ? 'w-[72px]' : 'w-[260px]'
        } ${mobileOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'}`}
    >
      {/* ========================================================
          A. KHU VỰC LOGO & THƯƠNG HIỆU (Header Sidebar - h-16)
          ======================================================== */}
      <div
        className={`h-16 flex items-center border-b border-white/10 shrink-0 ${collapsed ? 'justify-center px-0' : 'px-5 gap-3'
          }`}
      >
        <div className="w-9 h-9 rounded-lg bg-white p-[1px] border border-white/20 flex items-center justify-center shrink-0 shadow-xs transition-transform duration-200 hover:scale-105 overflow-hidden">
          <img
            src="/logo.webp"
            alt="Logo Trường Đại học Thủy Lợi"
            className="w-full h-full object-contain scale-105"
          />
        </div>

        {!collapsed && (
          <div className="min-w-0 flex-1 overflow-hidden flex flex-col justify-center">
            <span className="block text-[13.5px] font-bold text-white tracking-tight leading-tight whitespace-nowrap">
              TLU CAPSTONE
            </span>
            <span className="block text-[10.5px] text-blue-200 font-medium tracking-wide uppercase leading-tight whitespace-nowrap mt-0.5">
              TRƯỞNG BỘ MÔN
            </span>
          </div>
        )}

        {/* Nút đóng trên mobile drawer */}
        {mobileOpen && onMobileClose && (
          <button
            type="button"
            onClick={onMobileClose}
            className="lg:hidden p-1.5 text-blue-200 hover:text-white rounded-lg hover:bg-white/10 ml-auto cursor-pointer"
            aria-label="Đóng thanh điều hướng"
          >
            <X size={18} />
          </button>
        )}
      </div>

      {/* ========================================================
          B. KHU VỰC MENU ĐIỀU HƯỚNG (<nav>)
          ======================================================== */}
      <nav
        className="flex-1 overflow-y-auto px-3 py-3 space-y-2 scrollbar-thin scrollbar-thumb-white/20"
        aria-label="Menu trưởng bộ môn"
      >
        {visibleNavItems.map(renderNavItem)}

        {/* Nhóm chức năng giảng viên (TBM cũng là giảng viên) đặt bên dưới menu TBM */}
        {visibleLecturerNavItems.length > 0 && (
          <>
            {collapsed ? (
              <div className="mx-auto my-3 h-px w-8 bg-white/20" aria-hidden="true" />
            ) : (
              <div className="pt-3 mt-1 border-t border-white/10 px-3 pb-0.5">
                <span className="block text-[10.5px] font-semibold uppercase tracking-wider text-blue-200/70 truncate">
                  {DEPARTMENT_LECTURER_SECTION_LABEL}
                </span>
              </div>
            )}
            {visibleLecturerNavItems.map(renderNavItem)}
          </>
        )}

        {/* Hướng dẫn sử dụng: tải tài liệu hướng dẫn dành cho trưởng ngành */}
        <a
          href="/HuongDanSuDungHeThong_TruongNganh.docx"
          download="HuongDanSuDungHeThong_TruongNganh.docx"
          onClick={() => onMobileClose?.()}
          title={collapsed ? 'Hướng dẫn sử dụng' : undefined}
          className={`group relative h-10 rounded-lg flex items-center text-[13px] transition-all duration-150 select-none text-blue-100 font-medium hover:text-white hover:bg-white/10 ${collapsed
            ? 'w-11 mx-auto justify-center p-0'
            : 'w-full px-3 gap-3 justify-start'
            }`}
        >
          <BookOpen className="w-[18px] h-[18px] shrink-0" />
          {!collapsed && (
            <span className="truncate flex-1 text-left leading-5">Hướng dẫn sử dụng</span>
          )}
        </a>
      </nav>

      {/* ========================================================
          C. CHÂN SIDEBAR (Footer Sidebar)
          ======================================================== */}
      <div className="p-3 border-t border-white/10 mt-auto shrink-0">
        {/* Nút thu gọn chỉ có ý nghĩa trên desktop, mobile dùng nút X ở header */}
        <button
          type="button"
          onClick={onToggle}
          className={`hidden lg:flex h-10 items-center rounded-xl text-blue-100 hover:text-white hover:bg-white/10 transition-colors text-[13px] font-medium tracking-wide cursor-pointer ${collapsed
            ? 'w-11 mx-auto justify-center px-0'
            : 'w-full px-3 gap-3'
            }`}
          title={collapsed ? 'Mở rộng menu (Ctrl B)' : 'Thu gọn menu (Ctrl B)'}
          aria-label="Thu gọn hoặc mở rộng menu"
        >
          <span className="w-7 h-7 rounded-lg flex items-center justify-center shrink-0">
            {collapsed ? <PanelLeftOpen size={16} /> : <PanelLeftClose size={16} />}
          </span>

          {!collapsed && (
            <>
              <span className="truncate flex-1 text-left text-[13px] font-medium">Thu gọn menu</span>
              <span className="px-1.5 py-0.5 rounded bg-white/10 border border-white/20 text-[10px] font-semibold text-blue-200/90">
                Ctrl B
              </span>
            </>
          )}
        </button>

        <div className="mt-2 text-[10.5px] font-normal text-blue-200/50 text-center select-none truncate">
          {!collapsed ? 'v2.4.1 · TLU © 2025' : 'v2.4'}
        </div>
      </div>
    </aside>
  )
}

export default DepartmentSidebar
