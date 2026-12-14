import React, { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import {
  ChevronDown,
  ChevronRight,
  LogOut,
  Menu,
  PanelLeft,
  Settings,
  User,
} from 'lucide-react'
import { useLogout, useMyInfo } from '@/features/auth'
import { NotificationBell } from '@/features/notification'
import { getNavBreadcrumbs } from '@/shared/utils'
import { lecturerNavItems } from './lecturerNav.config'

interface LecturerHeaderProps {
  onToggleSidebar?: () => void
  onMobileToggle?: () => void
}

function getHeaderBreadcrumbTitle(pathname: string): string {
  if (pathname === '/lecturer' || pathname === '/lecturer/') return 'Tổng quan'
  if (pathname.includes('/supervisor-requests')) return 'Hướng dẫn › Duyệt đơn đăng ký HD'
  if (pathname.includes('/topic-proposals')) return 'Hướng dẫn › Duyệt tên đề tài'
  if (pathname.includes('/review/outline-review')) return 'Review › Duyệt đề cương'
  if (pathname.includes('/report-check')) return 'Hướng dẫn › Kiểm tra báo cáo'
  if (pathname.includes('/guiding-evaluation')) return 'Hướng dẫn › Đánh giá hướng dẫn'
  if (pathname.includes('/defense/councils')) return 'Bảo vệ đồ án › Hội đồng chấm bảo vệ'
  if (pathname.includes('/defense')) return 'Bảo vệ đồ án'
  if (pathname.includes('/templates')) return 'Tài liệu mẫu'
  if (pathname.includes('/profile')) return 'Thông tin cá nhân'
  const crumbs = getNavBreadcrumbs(lecturerNavItems, pathname)
  return crumbs.join(' › ') || 'Tổng quan'
}

export const LecturerHeader: React.FC<LecturerHeaderProps> = ({
  onToggleSidebar,
  onMobileToggle,
}) => {
  const navigate = useNavigate()
  const location = useLocation()
  const { data: user } = useMyInfo()
  const logout = useLogout()

  const [profileOpen, setProfileOpen] = useState(false)
  const profileRef = useRef<HTMLDivElement>(null)

  // Đóng dropdown khi click bên ngoài
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      const target = event.target as Node
      if (profileRef.current && !profileRef.current.contains(target)) {
        setProfileOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClickOutside)
    return () => document.removeEventListener('mousedown', handleClickOutside)
  }, [])

  const currentTitle = getHeaderBreadcrumbTitle(location.pathname)


  const displayName = user?.name || 'Giảng viên'
  const displayTitle = 'Giảng viên'
  const initials = displayName
    .replace(/^(PGS\.TS\.|TS\.|ThS\.|GS\.TS\.)\s*/, '')
    .trim()
    .split(/\s+/)
    .map((w) => w[0])
    .slice(-2)
    .join('')
    .toUpperCase() || 'MA'

  return (
    <header className="sticky top-0 z-30 h-16 bg-white border-b border-slate-200/90 px-4 sm:px-6 flex items-center justify-between shadow-[0_1px_3px_rgba(0,0,0,0.02)] select-none shrink-0">
      {/* ========================================================
          1. BÊN TRÁI: TOGGLE SIDEBAR & BREADCRUMB
          ======================================================== */}
      <div className="flex items-center gap-2 sm:gap-3 min-w-0">
        {/* Nút Hamburger cho màn hình Mobile */}
        <button
          type="button"
          onClick={onMobileToggle}
          className="lg:hidden p-2 text-slate-500 hover:text-slate-800 hover:bg-slate-100 rounded-lg transition-colors cursor-pointer"
          aria-label="Mở menu"
        >
          <Menu size={20} />
        </button>

        {/* Nút Toggle Sidebar Desktop */}
        <button
          type="button"
          onClick={onToggleSidebar}
          className="hidden lg:flex w-9 h-9 rounded-lg text-slate-500 hover:text-slate-800 hover:bg-slate-100 active:bg-slate-200 items-center justify-center transition cursor-pointer"
          title="Thu gọn / Mở rộng Sidebar"
          aria-label="Thu gọn / Mở rộng Sidebar"
        >
          <PanelLeft size={18} />
        </button>

        {/* Breadcrumb Navigation chuẩn theo gv_ui */}
        <nav
          className="hidden md:flex items-center gap-2 text-[12.5px] text-slate-500 min-w-0 ml-1"
          aria-label="Breadcrumb"
        >
          <Link
            to="/lecturer"
            className="hover:text-[#1565C0] transition font-medium whitespace-nowrap"
          >
            Trang chủ
          </Link>

          {currentTitle !== 'Tổng quan' && (
            <>
              <ChevronRight size={14} className="text-slate-400 shrink-0" />
              <span className="font-semibold text-slate-800 truncate" id="crumbCurrent">
                {currentTitle}
              </span>
            </>
          )}
        </nav>
      </div>

      {/* ========================================================
          2. BÊN PHẢI: THÔNG BÁO & USER PROFILE
          (không hiện học kỳ ở header: từng màn có bộ lọc Năm học / Học kỳ riêng)
          ======================================================== */}
      <div className="flex items-center gap-2 sm:gap-2.5 shrink-0">
        {/* Chuông thông báo */}
        <NotificationBell fallbackCount={3} />

        {/* User Profile Pill & Dropdown */}
        <div className="relative" ref={profileRef}>
          <button
            type="button"
            onClick={() => setProfileOpen(!profileOpen)}
            className="flex items-center gap-2.5 h-11 px-1.5 rounded-lg hover:bg-slate-100 transition-colors text-left cursor-pointer group"
            aria-expanded={profileOpen}
            aria-haspopup="true"
          >
            {/* Avatar chữ cái đại diện */}
            <div className="w-9 h-9 rounded-full bg-gradient-to-br from-sky-400 to-blue-700 text-white flex items-center justify-center font-bold text-[12px] shadow shrink-0">
              {initials}
            </div>

            {/* Thông tin tên & Chức danh */}
            <div className="hidden sm:flex flex-col leading-tight min-w-0">
              <span className="text-[12.5px] font-semibold text-slate-800 leading-tight truncate max-w-[180px]">
                {displayName}
              </span>
              <span className="text-[10.5px] text-slate-500 font-normal leading-tight truncate max-w-[180px] mt-0.5">
                {displayTitle}
              </span>
            </div>

            <ChevronDown
              size={14}
              className={`text-slate-400 group-hover:text-slate-600 transition-transform duration-200 shrink-0 ${
                profileOpen ? 'rotate-180' : ''
              }`}
            />
          </button>

          {/* Dropdown Menu Profile */}
          {profileOpen && (
            <div className="absolute right-0 mt-2 w-[260px] rounded-xl bg-white shadow-xl border border-slate-200 p-2 z-50 animate-in fade-in zoom-in-95 duration-150">
              {/* Header của Profile Dropdown */}
              <div className="flex items-center gap-3 px-3 py-3 border-b border-slate-100 mb-1">
                <span className="w-11 h-11 rounded-full bg-gradient-to-br from-sky-400 to-blue-700 flex items-center justify-center text-white font-bold text-[14px] shrink-0">
                  {initials}
                </span>
                <div className="min-w-0">
                  <div className="text-[13.5px] font-bold text-slate-900 truncate">
                    {displayName}
                  </div>
                  <div className="text-[11.5px] text-slate-500 truncate">
                    Trường Đại học Thủy lợi
                  </div>
                </div>
              </div>

              {/* Danh sách hành động */}
              <div className="py-0.5">
                <button
                  type="button"
                  onClick={() => {
                    setProfileOpen(false)
                    navigate('/lecturer/profile')
                  }}
                  className="w-full flex items-center gap-3 px-3 py-2 rounded-lg text-[13px] font-medium text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
                >
                  <User size={16} className="text-slate-400 shrink-0" />
                  <span>Trang cá nhân</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setProfileOpen(false)
                    navigate('/lecturer')
                  }}
                  className="w-full flex items-center gap-3 px-3 py-2 rounded-lg text-[13px] font-medium text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
                >
                  <Settings size={16} className="text-slate-400 shrink-0" />
                  <span>Cài đặt</span>
                </button>
              </div>

              {/* Nút Đăng xuất */}
              <div className="pt-1 mt-1 border-t border-slate-100">
                <button
                  type="button"
                  onClick={() => logout.mutate()}
                  disabled={logout.isPending}
                  className="w-full flex items-center gap-3 px-3 py-2 rounded-lg text-[13px] font-semibold text-rose-600 hover:bg-rose-50 transition-colors cursor-pointer disabled:cursor-not-allowed disabled:opacity-60"
                >
                  <LogOut size={16} className="text-rose-500 shrink-0" />
                  <span>{logout.isPending ? 'Đang đăng xuất...' : 'Đăng xuất'}</span>
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </header>
  )
}

export default LecturerHeader
