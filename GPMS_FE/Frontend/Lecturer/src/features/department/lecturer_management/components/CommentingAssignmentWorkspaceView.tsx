import { useMemo } from 'react'
import {
  Search,
  Sparkles,
  UserCheck,
  Check,
  BookOpen,
  X,
  Loader2,
  ShieldAlert,
  ArrowUpDown,
} from 'lucide-react'
import { Button } from '@/shared/components/ui/button'
import { Badge } from '@/shared/components/ui/badge'
import { Input } from '@/shared/components/ui/input'
import { ResizableSplit } from '@/shared/components/ui/resizable-split'
import { cn } from '@/shared/utils/cn'
import type { SemesterOption } from '@/features/department/student_management'
import { AutoDistributeModal } from './AutoDistributeModal'
import { SemesterScopeFilter } from './SemesterScopeFilter'
import { useCommentingAssignment } from '../hooks/useCommentingAssignment'
import { hasAnySupervisorConflict } from '../utils/commenting.mapper'
import type { LecturerCategory, LecturerSort } from '../types/commenting.types'

interface CommentingAssignmentWorkspaceViewProps {
  semesterId: string
  semesterName?: string
  academicYear?: string
  academicYears?: string[]
  termsOfYear?: SemesterOption[]
  selectedYear?: string
  selectedSemesterId?: string
  onYearChange?: (year: string) => void
  onSemesterChange?: (semesterId: string) => void
  semestersLoading?: boolean
}

export function CommentingAssignmentWorkspaceView({
  semesterId,
  academicYears,
  termsOfYear,
  selectedYear,
  selectedSemesterId,
  onYearChange,
  onSemesterChange,
  semestersLoading = false,
}: CommentingAssignmentWorkspaceViewProps) {
  const {
    filters,
    setFilters,
    selectedIds,
    selectedLecturerId,
    setSelectedLecturerId,
    selectedLecturer,
    hasSelectedConflict,
    lecturers,
    allLecturers,
    students,
    stats,
    isLoading,
    isAssigningManual,
    isPreviewLoading,
    isConfirmingAutoDistribute,
    isPreviewOpen,
    setIsPreviewOpen,
    previewData,
    handleToggleSelect,
    handleSelectAllVisible,
    handleClearSelection,
    handleAssignCurrentSelection,
    handlePreviewAutoDistribute,
    handleConfirmAutoDistribute,
  } = useCommentingAssignment({ semesterId })

  const isAllVisibleSelected =
    students.length > 0 && students.every((s) => selectedIds.includes(s.id))
  const isSomeVisibleSelected =
    students.some((s) => selectedIds.includes(s.id)) && !isAllVisibleSelected

  // Đổi thứ tự sắp xếp theo số lượng SV đang nhận
  const toggleLecturerSort = () => {
    setFilters((prev) => {
      let nextSort: LecturerSort = 'asc'
      if (prev.lecturerSort === 'asc') nextSort = 'desc'
      else if (prev.lecturerSort === 'desc') nextSort = 'default'
      else nextSort = 'asc'
      return { ...prev, lecturerSort: nextSort }
    })
  }

  const setCategory = (cat: LecturerCategory) => {
    setFilters((prev) => ({ ...prev, lecturerCategory: cat }))
  }

  const currentCategory = filters.lecturerCategory || 'internal'

  const selectedStudents = useMemo(() => {
    if (selectedIds.length === 0) return []
    const idSet = new Set(selectedIds)
    return students.filter((s) => idSet.has(s.id))
  }, [students, selectedIds])

  return (
    <div className="flex flex-col flex-1 min-h-0 h-full overflow-hidden space-y-3">
      {/* --------------------------------------------------------------------- */}
      {/* 1. TOP ACTIONS & FILTERS BAR: NĂM HỌC, HỌC KỲ (TRÁI) & PHÂN CÔNG NHANH (PHẢI) */}
      {/* --------------------------------------------------------------------- */}
      <div className="shrink-0 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        {/* Đầu dòng bên trái: Năm học, Học kỳ (đồng bộ với toàn bộ màn TBM) */}
        <SemesterScopeFilter
          selectedYear={selectedYear || ''}
          selectedSemesterId={selectedSemesterId || ''}
          academicYears={academicYears ?? []}
          termsOfYear={termsOfYear ?? []}
          isLoading={semestersLoading}
          onYearChange={(y) => onYearChange?.(y)}
          onSemesterChange={(s) => onSemesterChange?.(s)}
        />

        {/* Cuối dòng bên phải: Nút Phân công nhanh (Chia đều) */}
        <div className="flex items-center gap-2 shrink-0">
          <Button
            onClick={() => handlePreviewAutoDistribute()}
            disabled={stats.unassigned === 0 || isPreviewLoading || isLoading}
            className="h-9 rounded-lg bg-[#1565C0] hover:bg-[#0D47A1] text-white shadow-xs font-semibold cursor-pointer text-[13px]"
          >
            {isPreviewLoading ? (
              <>
                <Loader2 className="w-4 h-4 mr-2 animate-spin" />
                Đang tính toán chia đều...
              </>
            ) : (
              <>
                <Sparkles className="w-4 h-4 mr-1.5" />
                Phân công nhanh (Chia đều)
              </>
            )}
          </Button>
        </div>
      </div>

      {/* --------------------------------------------------------------------- */}
      {/* 2. MAIN 2-COLUMN SPLIT WORKSPACE                                      */}
      {/* --------------------------------------------------------------------- */}
      <ResizableSplit
        className="flex-1 min-h-0 w-full items-stretch"
        stackBelowLg
        sizedPane="end"
        defaultSize={480}
        minSize={340}
        maxSize={820}
        minOtherSize={520}
        storageKey="department.commenting-assignment"
        startClassName="flex min-h-0"
        endClassName="flex min-h-0"
        start={
        /* CỘT TRÁI: DANH SÁCH SINH VIÊN / ĐỀ TÀI */
        <div className="flex-1 min-w-0 min-h-0 flex flex-col space-y-2">
          {/* HÀNG 1: Tabs chuyển trạng thái (trái) + Ô tìm kiếm giãn full phần còn lại (phải) */}
          <div className="shrink-0 flex flex-col sm:flex-row sm:items-center gap-2.5">
            <div className="inline-flex shrink-0 h-9 p-1 rounded-lg border border-slate-200/90 bg-slate-100 text-[13px] font-semibold items-stretch gap-1.5 overflow-hidden">
              <button
                type="button"
                onClick={() => setFilters((prev) => ({ ...prev, status: 'ALL' }))}
                className={cn(
                  'px-3 rounded-md flex items-center justify-center gap-1.5 transition cursor-pointer whitespace-nowrap',
                  filters.status === 'ALL'
                    ? 'bg-white text-[#1565C0] shadow-xs font-bold ring-1 ring-blue-200/80'
                    : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium',
                )}
              >
                <span>Tất cả</span>
                <span
                  className={cn(
                    'px-1.5 py-0.5 text-[11px] font-bold rounded-full',
                    filters.status === 'ALL'
                      ? 'bg-[#E3F2FD] text-[#1565C0]'
                      : 'bg-slate-300/80 text-slate-600',
                  )}
                >
                  {stats.total}
                </span>
              </button>
              <button
                type="button"
                onClick={() => setFilters((prev) => ({ ...prev, status: 'UNASSIGNED' }))}
                className={cn(
                  'px-3 rounded-md flex items-center justify-center gap-1.5 transition cursor-pointer whitespace-nowrap',
                  filters.status === 'UNASSIGNED'
                    ? 'bg-white text-[#1565C0] shadow-xs font-bold ring-1 ring-blue-200/80'
                    : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium',
                )}
              >
                <span>Chưa phân công</span>
                <span
                  className={cn(
                    'px-1.5 py-0.5 text-[11px] font-bold rounded-full',
                    filters.status === 'UNASSIGNED'
                      ? 'bg-[#E3F2FD] text-[#1565C0]'
                      : 'bg-slate-300/80 text-slate-600',
                  )}
                >
                  {stats.unassigned}
                </span>
              </button>
              <button
                type="button"
                onClick={() => setFilters((prev) => ({ ...prev, status: 'ASSIGNED' }))}
                className={cn(
                  'px-3 rounded-md flex items-center justify-center gap-1.5 transition cursor-pointer whitespace-nowrap',
                  filters.status === 'ASSIGNED'
                    ? 'bg-white text-[#1565C0] shadow-xs font-bold ring-1 ring-blue-200/80'
                    : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium',
                )}
              >
                <span>Đã phân công</span>
                <span
                  className={cn(
                    'px-1.5 py-0.5 text-[11px] font-bold rounded-full',
                    filters.status === 'ASSIGNED'
                      ? 'bg-[#E3F2FD] text-[#1565C0]'
                      : 'bg-slate-300/80 text-slate-600',
                  )}
                >
                  {stats.assigned}
                </span>
              </button>
            </div>

            {/* Ô tìm kiếm sinh viên giãn full phần còn lại bên phải tabs (style đồng bộ SupervisorWorkspaceView) */}
            <div className="relative flex-1 min-w-[180px]">
              <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400 pointer-events-none" />
              <Input
                value={filters.search}
                onChange={(e) => setFilters((prev) => ({ ...prev, search: e.target.value }))}
                placeholder="Tìm theo MSSV, tên SV, đề tài..."
                className="w-full h-9 pl-9 pr-8 bg-white border border-slate-300 rounded-lg text-[13px] text-slate-800 placeholder-slate-400 focus-visible:outline-none focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 transition shadow-xs"
              />
              {filters.search && (
                <button
                  type="button"
                  onClick={() => setFilters((prev) => ({ ...prev, search: '' }))}
                  className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 cursor-pointer"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              )}
            </div>
          </div>

          {/* Thanh thông báo khi có sinh viên được tích chọn */}
          {selectedIds.length > 0 && (
            <div className="shrink-0 flex items-center justify-between p-2.5 px-3.5 bg-blue-50 border border-blue-200 rounded-lg text-xs text-blue-900 animate-in fade-in duration-150">
              <div className="flex items-center gap-2">
                <UserCheck className="w-4 h-4 text-blue-600 shrink-0" />
                <span>
                  Đã tích chọn <strong>{selectedIds.length}</strong> sinh viên. Chọn một Giảng viên ở cột bên phải rồi bấm <strong>Gán ({selectedIds.length} SV)</strong>.
                </span>
              </div>
              <button
                type="button"
                onClick={handleClearSelection}
                className="text-blue-700 hover:text-blue-900 font-semibold underline text-xs cursor-pointer"
              >
                Bỏ chọn tất cả
              </button>
            </div>
          )}

          {/* Bảng sinh viên */}
          <div className="flex-1 min-h-0 bg-white border border-slate-200 rounded-xl shadow-xs overflow-y-auto overflow-x-auto">
            {isLoading ? (
              <div className="flex flex-col items-center justify-center py-24 text-slate-500">
                <Loader2 className="w-8 h-8 animate-spin text-[#1565C0] mb-2" />
                <p className="text-sm">Đang tải danh sách sinh viên...</p>
              </div>
            ) : students.length === 0 ? (
              <div className="flex flex-col items-center justify-center py-20 text-slate-400 space-y-2">
                <BookOpen className="w-10 h-10 text-slate-300" />
                <p className="text-sm font-medium text-slate-500">Không tìm thấy sinh viên nào phù hợp</p>
                <p className="text-xs text-slate-400">Thử thay đổi từ khóa tìm kiếm hoặc tab trạng thái</p>
              </div>
            ) : (
              <table className="w-full text-left text-sm">
                <thead className="bg-slate-100 text-[11px] font-bold tracking-wider text-slate-700 uppercase border-b border-slate-200 sticky top-0 z-10">
                  <tr>
                    <th className="w-10 py-3 px-3 text-center">
                      <input
                        type="checkbox"
                        checked={isAllVisibleSelected}
                        ref={(el) => {
                          if (el) el.indeterminate = isSomeVisibleSelected
                        }}
                        onChange={(e) => handleSelectAllVisible(e.target.checked)}
                        className="rounded border-slate-300 text-[#1565C0] focus:ring-[#1565C0] cursor-pointer"
                        title="Chọn tất cả sinh viên đang hiển thị"
                      />
                    </th>
                    <th className="py-3 px-3">Sinh viên</th>
                    <th className="py-3 px-3">Đề tài tốt nghiệp</th>
                    <th className="py-3 px-3">GV Hướng dẫn</th>
                    <th className="py-3 px-3">GV Nhận xét</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {students.map((student) => {
                    const isSelected = selectedIds.includes(student.id)
                    return (
                      <tr
                        key={student.id}
                        onClick={() => handleToggleSelect(student.id)}
                        className={cn(
                          'cursor-pointer transition-colors',
                          isSelected ? 'bg-blue-50/60' : 'hover:bg-slate-50/80',
                        )}
                      >
                        {/* Checkbox */}
                        <td
                          className="py-3 px-3 text-center"
                          onClick={(e) => e.stopPropagation()}
                        >
                          <input
                            type="checkbox"
                            checked={isSelected}
                            onChange={() => handleToggleSelect(student.id)}
                            className="rounded border-slate-300 text-[#1565C0] focus:ring-[#1565C0] cursor-pointer"
                          />
                        </td>

                        {/* Sinh viên: Chỉ hiện Tên sinh viên (Mã sinh viên) */}
                        <td className="py-3 px-3">
                          <div className="flex items-center gap-1.5 flex-wrap">
                            <span className="font-semibold text-slate-900 text-[13.5px]">
                              {student.studentName}
                            </span>
                            <span className="text-slate-500 font-mono text-xs">
                              ({student.studentCode})
                            </span>
                          </div>
                        </td>

                        {/* Tên đề tài */}
                        <td className="py-3 px-3 max-w-[220px]">
                          <div
                            className="text-xs text-slate-700 line-clamp-2"
                            title={student.topicTitle}
                          >
                            {student.topicTitle}
                          </div>
                        </td>

                        {/* GV Hướng dẫn */}
                        <td className="py-3 px-3">
                          <div className="text-xs font-medium text-slate-800">
                            {student.supervisorName}
                          </div>
                          {student.coSupervisorName && (
                            <div className="text-[11px] text-slate-500">
                              Đồng HD: {student.coSupervisorName}
                            </div>
                          )}
                        </td>

                        {/* GV Nhận xét */}
                        <td className="py-3 px-3">
                          {student.commentingLecturerName ? (
                            <Badge
                              variant="outline"
                              className={cn(
                                'text-xs font-medium',
                                student.isConflict
                                  ? 'bg-rose-50 text-rose-700 border-rose-200'
                                  : 'bg-emerald-50 text-emerald-700 border-emerald-200',
                              )}
                            >
                              {student.isConflict ? (
                                <ShieldAlert className="w-3 h-3 mr-1 text-rose-600 shrink-0" />
                              ) : (
                                <Check className="w-3 h-3 mr-1 shrink-0" />
                              )}
                              <span>{student.commentingLecturerName}</span>
                              {student.isConflict && (
                                <span className="ml-1 text-[11px] font-semibold text-rose-600">
                                  (Trùng GVHD)
                                </span>
                              )}
                            </Badge>
                          ) : (
                            <Badge
                              variant="outline"
                              className="bg-amber-50 text-amber-700 border-amber-200 text-xs font-medium"
                            >
                              Chưa phân công
                            </Badge>
                          )}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            )}
          </div>
        </div>
        }
        end={
        /* CỘT PHẢI: DANH SÁCH GIẢNG VIÊN */
        <div className="flex-1 min-w-0 min-h-0 flex flex-col space-y-2">
          {/* HÀNG 1: Ô tìm kiếm giảng viên & Nút Gán (X SV) */}
          <div className="shrink-0 flex items-center gap-2">
            <div className="relative flex-1">
              <input
                type="text"
                placeholder="Tìm theo tên giảng viên, học hàm, bộ môn..."
                value={filters.lecturerSearch || ''}
                onChange={(e) =>
                  setFilters((prev) => ({ ...prev, lecturerSearch: e.target.value }))
                }
                className="w-full h-9 pl-9 pr-8 bg-white border border-slate-300 rounded-lg text-[13px] text-slate-800 placeholder-slate-400 focus:outline-none focus:border-[#1565C0] focus:ring-2 focus:ring-blue-100 transition shadow-xs"
              />
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
              {filters.lecturerSearch && (
                <button
                  type="button"
                  onClick={() => setFilters((prev) => ({ ...prev, lecturerSearch: '' }))}
                  className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 cursor-pointer"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              )}
            </div>

            {/* Nút Gán (X SV) */}
            <button
              type="button"
              onClick={handleAssignCurrentSelection}
              disabled={
                selectedIds.length === 0 ||
                !selectedLecturer ||
                hasSelectedConflict ||
                isAssigningManual
              }
              title={
                selectedIds.length === 0
                  ? 'Tích chọn sinh viên ở bảng bên trái trước khi gán'
                  : !selectedLecturer
                    ? 'Chọn một giảng viên ở danh sách bên dưới'
                    : hasSelectedConflict
                      ? 'Không thể gán: Trùng với GVHD của sinh viên đang chọn'
                      : `Gán cho ${selectedIds.length} sinh viên đã chọn`
              }
              className={cn(
                'h-9 px-4 rounded-lg text-[13px] font-semibold transition shadow-xs flex items-center justify-center shrink-0',
                selectedIds.length > 0 && selectedLecturer && !hasSelectedConflict && !isAssigningManual
                  ? 'bg-[#1565C0] hover:bg-[#0D47A1] text-white cursor-pointer active:scale-98'
                  : 'bg-slate-300 text-slate-500 cursor-not-allowed',
              )}
            >
              {isAssigningManual ? (
                <>
                  <Loader2 className="w-3.5 h-3.5 mr-1.5 animate-spin" />
                  Đang gán...
                </>
              ) : (
                <span>Gán ({selectedIds.length} SV)</span>
              )}
            </button>
          </div>

          {/* HÀNG 2: 4 Tabs danh mục đơn vị (style đồng bộ SupervisorWorkspaceView) */}
          <div className="shrink-0 h-10 bg-slate-100 p-1 rounded-xl border border-slate-200/90 flex items-stretch gap-1.5 text-[12.5px] font-semibold overflow-hidden">
            <button
              type="button"
              onClick={() => setCategory('all')}
              className={cn(
                'flex-1 px-2 rounded-lg flex items-center justify-center transition text-center cursor-pointer whitespace-nowrap',
                currentCategory === 'all'
                  ? 'bg-white text-[#1565C0] shadow-xs font-bold ring-1 ring-blue-200/80'
                  : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium',
              )}
            >
              Tất cả
            </button>
            <button
              type="button"
              onClick={() => setCategory('internal')}
              className={cn(
                'flex-1 px-2 rounded-lg flex items-center justify-center transition text-center cursor-pointer whitespace-nowrap',
                currentCategory === 'internal'
                  ? 'bg-white text-[#1565C0] shadow-xs font-bold ring-1 ring-blue-200/80'
                  : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium',
              )}
            >
              Trong bộ môn
            </button>
            <button
              type="button"
              onClick={() => setCategory('dept_ext')}
              className={cn(
                'flex-1 px-2 rounded-lg flex items-center justify-center transition text-center cursor-pointer whitespace-nowrap',
                currentCategory === 'dept_ext'
                  ? 'bg-white text-[#1565C0] shadow-xs font-bold ring-1 ring-blue-200/80'
                  : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium',
              )}
            >
              Ngoài bộ môn
            </button>
            <button
              type="button"
              onClick={() => setCategory('univ_ext')}
              className={cn(
                'flex-1 px-2 rounded-lg flex items-center justify-center transition text-center cursor-pointer whitespace-nowrap',
                currentCategory === 'univ_ext'
                  ? 'bg-white text-[#1565C0] shadow-xs font-bold ring-1 ring-blue-200/80'
                  : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium',
              )}
            >
              Ngoài trường
            </button>
          </div>

          {/* HÀNG 3: Bảng danh sách Giảng viên (Khung viền + Header sticky + Body cuộn bằng chiều cao bảng trái) */}
          <div className="flex-1 min-h-0 bg-white border border-slate-200 rounded-xl shadow-xs overflow-y-auto">
            {/* Tiêu đề bảng Giảng viên: CHỌN | TÊN GIẢNG VIÊN | ⇅ ĐANG NHẬN */}
            <div className="sticky top-0 z-10 grid grid-cols-12 bg-slate-100 text-[11px] font-bold text-slate-700 uppercase tracking-wider h-10 px-3 border-b border-slate-200 items-center">
              <div className="col-span-2 text-center">CHỌN</div>
              <div className="col-span-7">TÊN GIẢNG VIÊN</div>
              <div className="col-span-3 flex items-center justify-center gap-1">
                <button
                  type="button"
                  onClick={toggleLecturerSort}
                  className="flex items-center gap-1 hover:text-blue-600 transition cursor-pointer select-none"
                  title="Nhấn để đổi thứ tự sắp xếp theo số lượng SV"
                >
                  <ArrowUpDown className="w-3.5 h-3.5 text-slate-500" />
                  <span>ĐANG NHẬN</span>
                </button>
              </div>
            </div>

            {/* Thân danh sách Giảng viên */}
            <div className="divide-y divide-slate-100">
              {isLoading ? (
                <div className="flex flex-col items-center justify-center py-20 text-slate-500">
                  <Loader2 className="w-6 h-6 animate-spin text-blue-600 mb-2" />
                  <p className="text-xs">Đang tải danh sách giảng viên...</p>
                </div>
              ) : lecturers.length === 0 ? (
                <div className="py-16 text-center text-slate-400 text-xs">
                  Không tìm thấy giảng viên nào trong mục này
                </div>
              ) : (
                lecturers.map((l) => {
                  const isConflictLecturer =
                    selectedStudents.length > 0 && hasAnySupervisorConflict(selectedStudents, l)
                  const isSelected = !isConflictLecturer && selectedLecturerId === l.id

                  return (
                    <label
                      key={l.id}
                      onClick={(e) => {
                        if (isConflictLecturer) {
                          e.preventDefault()
                          return
                        }
                        setSelectedLecturerId(l.id)
                      }}
                      title={isConflictLecturer ? 'Trùng GVHD của sinh viên đã chọn' : undefined}
                      className={cn(
                        'grid grid-cols-12 items-center py-3 px-3 transition-colors select-none',
                        isConflictLecturer
                          ? 'opacity-45 bg-slate-50/70 cursor-not-allowed'
                          : isSelected
                            ? 'bg-blue-50/60 cursor-pointer'
                            : 'hover:bg-slate-50/80 cursor-pointer',
                      )}
                    >
                      {/* Cột Radio Chọn */}
                      <div className="col-span-2 flex items-center justify-center">
                        <input
                          type="radio"
                          name="commentingLecturerSelect"
                          value={l.id}
                          checked={isSelected}
                          disabled={isConflictLecturer}
                          onChange={() => {
                            if (!isConflictLecturer) setSelectedLecturerId(l.id)
                          }}
                          className="w-4 h-4 text-blue-600 focus:ring-blue-500 cursor-pointer disabled:cursor-not-allowed"
                        />
                      </div>

                      {/* Cột Tên giảng viên · Bộ môn / Đơn vị công tác */}
                      <div className="col-span-7 flex items-center gap-1 text-[13px] min-w-0 pr-2">
                        <span className="font-bold text-slate-900 shrink-0">
                          {l.displayName}
                        </span>
                        <span className="text-slate-400 font-normal shrink-0">·</span>
                        <span
                          className="text-slate-500 font-normal truncate"
                          title={l.subLabel}
                        >
                          {l.subLabel}
                        </span>
                      </div>

                      {/* Cột Đang nhận (Pill badge chuẩn ảnh mẫu) */}
                      <div className="col-span-3 flex items-center justify-center">
                        <span className="inline-flex items-center justify-center px-3 py-0.5 rounded-full text-xs font-semibold border border-blue-300 text-blue-600 bg-blue-50/60 min-w-[50px]">
                          {l.commentingStudentCount} SV
                        </span>
                      </div>
                    </label>
                  )
                })
              )}
            </div>
          </div>
        </div>
        }
      />

      {/* --------------------------------------------------------------------- */}
      {/* 3. MODAL PREVIEW PHÂN CÔNG CHIA ĐỀU                                    */}
      {/* --------------------------------------------------------------------- */}
      <AutoDistributeModal
        isOpen={isPreviewOpen}
        onClose={() => setIsPreviewOpen(false)}
        onConfirm={handleConfirmAutoDistribute}
        isLoading={isConfirmingAutoDistribute}
        lecturers={allLecturers}
        previewAssignments={previewData}
      />
    </div>
  )
}
