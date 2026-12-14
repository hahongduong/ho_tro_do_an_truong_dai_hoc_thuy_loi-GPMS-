/** Gốc URL của các trang giảng viên khi chạy trong Cổng Giảng viên */
export const LECTURER_BASE_PATH = '/lecturer'
/** Gốc URL của các trang giảng viên khi trưởng bộ môn dùng ngay trong Cổng Trưởng bộ môn */
export const DEPARTMENT_LECTURER_BASE_PATH = '/department/lecturer'

/** Đổi đường dẫn '/lecturer/...' sang gốc khác (VD '/department/lecturer/...') */
export function rebaseLecturerPath(path: string, basePath: string): string {
  if (basePath === LECTURER_BASE_PATH) return path
  if (path === LECTURER_BASE_PATH) return basePath
  if (path.startsWith(`${LECTURER_BASE_PATH}/`)) {
    return `${basePath}${path.slice(LECTURER_BASE_PATH.length)}`
  }
  return path
}

/**
 * Các trang giảng viên được gắn ở 2 nơi: /lecturer/... và /department/lecturer/...
 * (trưởng bộ môn dùng chức năng giảng viên ngay trong màn TBM).
 * Hook trả về gốc URL hiện tại để link nội bộ không nhảy sang portal khác.
 *
 * Đọc window.location thay vì useLocation() để component vẫn chạy được khi render
 * ngoài <Router> (VD trong test). Gốc URL không đổi trong suốt thời gian trang được mở:
 * chuyển giữa 2 portal là đổi layout → trang được mount lại.
 */
export function useLecturerBasePath(): string {
  const pathname = typeof window === 'undefined' ? '' : window.location.pathname
  return pathname === DEPARTMENT_LECTURER_BASE_PATH ||
    pathname.startsWith(`${DEPARTMENT_LECTURER_BASE_PATH}/`)
    ? DEPARTMENT_LECTURER_BASE_PATH
    : LECTURER_BASE_PATH
}
