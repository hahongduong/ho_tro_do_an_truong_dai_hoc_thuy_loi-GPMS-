import { useState, useMemo, useEffect } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import {
  Download,
  Lock,
  Search,
  SlidersHorizontal,
  Trash2,
  Upload,
  UserCheck,
} from 'lucide-react'
import { Button, Input, Select, Skeleton, TablePagination } from '@/shared/components/ui'
import { toast } from '@/shared/components/feedback'
import { saveBlob } from '@/shared/utils/download'
import { toSpringPage } from '@/shared/utils/springPage'
import { cn } from '@/shared/utils/cn'
import { getAvatarInitials, getAvatarColor, getTeacherPlainName } from '../utils/teacherDisplay'
import type { MajorOption, SemesterOption } from '@/features/department/student_management'
import type { SupervisorLecturer, SupervisorStudent } from '../types'
import { useManagedMajor } from '../hooks/useTeachers'
import { supervisorService } from '../services/supervisor.service'
import { QuotaConfigModal } from './QuotaConfigModal'
import { AssignedStudentsModal } from './AssignedStudentsModal'
import { SemesterScopeFilter } from './SemesterScopeFilter'
import { ImportAdvisorsDialog } from './ImportAdvisorsDialog'
import { RemoveSupervisorDialog } from './RemoveSupervisorDialog'

interface SupervisorOverviewViewProps {
  lecturers: SupervisorLecturer[]
  students: SupervisorStudent[]
  majors?: MajorOption[]
  selectedYear: string
  selectedSemesterId: string
  academicYears: string[]
  termsOfYear: SemesterOption[]
  isLoading?: boolean
  // Kỳ đã chốt danh sách phân công GVHD → BE chặn loại bỏ GVHD (ASSIGNMENT_ALREADY_LOCKED)
  isLocked?: boolean
  lockedAt?: string | null
  lockedByName?: string | null
  onYearChange: (year: string) => void
  onSemesterChange: (semesterId: string) => void
  onRemoveLecturer: (id: string) => void | Promise<void>
  onOpenWorkspace: () => void
}

const PAGE_SIZE_OPTIONS = [15, 25, 50]

export function SupervisorOverviewView({
  lecturers,
  students,
  majors,
  selectedYear,
  selectedSemesterId,
  academicYears,
  termsOfYear,
  isLoading,
  isLocked = false,
  lockedAt,
  lockedByName,
  onYearChange,
  onSemesterChange,
  onRemoveLecturer,
  onOpenWorkspace,
}: SupervisorOverviewViewProps) {
  const { data: managedMajor } = useManagedMajor()
  const [search, setSearch] = useState('')
  const [deptFilter, setDeptFilter] = useState('all')
  const [hasInitializedDept, setHasInitializedDept] = useState(false)
  const [unitFilter, setUnitFilter] = useState<'all' | 'internal' | 'external'>('all')
  const [statusFilter, setStatusFilter] = useState<'all' | 'active' | 'unassigned'>('all')

  // Mới vào trang tự động gán bộ lọc ngành theo ngành phụ trách của Trưởng bộ môn
  useEffect(() => {
    if (!hasInitializedDept && managedMajor?.name) {
      setDeptFilter(managedMajor.name)
      setHasInitializedDept(true)
    }
  }, [managedMajor, hasInitializedDept])

  const [page, setPage] = useState(0)
  const [pageSize, setPageSize] = useState(15)

  const queryClient = useQueryClient()
  const [configOpen, setConfigOpen] = useState(false)
  const [importAdvisorOpen, setImportAdvisorOpen] = useState(false)
  const [viewLecturer, setViewLecturer] = useState<SupervisorLecturer | null>(null)
  const [removeLecturerTarget, setRemoveLecturerTarget] = useState<SupervisorLecturer | null>(null)
  const [isRemoving, setIsRemoving] = useState(false)
  const [isExporting, setIsExporting] = useState(false)

  const currentSemesterName = useMemo(() => {
    const currentTerm = termsOfYear.find(
      (t) => t.publicId === selectedSemesterId || String(t.id) === selectedSemesterId,
    )
    if (currentTerm) {
      return `${currentTerm.term || currentTerm.name} (${selectedYear})`
    }
    return 'Kỳ hiện tại'
  }, [termsOfYear, selectedSemesterId, selectedYear])

  // Lọc danh sách
  const filteredLecturers = useMemo(() => {
    return lecturers.filter((l) => {
      if (search.trim()) {
        const q = search.trim().toLowerCase()
        const mName = l.name.toLowerCase().includes(q)
        const mEmail = (l.email || '').toLowerCase().includes(q)
        const mDept = (l.department || '').toLowerCase().includes(q)
        if (!mName && !mEmail && !mDept) return false
      }

      if (unitFilter === 'internal') {
        if (l.category === 'univ_ext') return false
      } else if (unitFilter === 'external') {
        if (l.category !== 'univ_ext') return false
      }

      if (deptFilter !== 'all') {
        const deptStr = (l.department || '').toLowerCase()
        const filterStr = deptFilter.toLowerCase()
        if (!deptStr.includes(filterStr) && !filterStr.includes(deptStr)) return false
      }

      if (statusFilter === 'active' && (l.assigned || 0) === 0) return false
      if (statusFilter === 'unassigned' && (l.assigned || 0) > 0) return false

      return true
    })
  }, [lecturers, search, deptFilter, unitFilter, statusFilter])

  // Phân trang
  const totalElements = filteredLecturers.length
  const totalPages = Math.max(1, Math.ceil(totalElements / pageSize))
  const currentPage = Math.min(page, totalPages - 1)
  const pagedLecturers = filteredLecturers.slice(
    currentPage * pageSize,
    (currentPage + 1) * pageSize,
  )
  const pagedData = useMemo(
    () =>
      toSpringPage(
        {
          content: pagedLecturers,
          number: currentPage,
          size: pageSize,
          totalElements,
        },
        { page: currentPage, size: pageSize },
      ),
    [pagedLecturers, currentPage, pageSize, totalElements],
  )

  const handleRemove = (e: React.MouseEvent, l: SupervisorLecturer) => {
    e.stopPropagation()
    if (isLocked) {
      toast.warning('Danh sách phân công GVHD của kỳ đã được chốt, không thể loại bỏ giảng viên!')
      return
    }
    if (l.assigned > 0) {
      toast.warning('Không thể loại bỏ giảng viên đang có sinh viên hướng dẫn!')
      return
    }
    if ((l.pendingRegistrations ?? 0) > 0) {
      toast.warning(
        `Không thể loại bỏ giảng viên còn ${l.pendingRegistrations} đơn đăng ký đang chờ duyệt!`,
      )
      return
    }
    setRemoveLecturerTarget(l)
  }

  const handleConfirmRemove = async () => {
    if (!removeLecturerTarget) return
    setIsRemoving(true)
    try {
      await onRemoveLecturer(removeLecturerTarget.id)
      setRemoveLecturerTarget(null)
    } catch {
      // Đã có toast thông báo lỗi ở onRemoveLecturer
    } finally {
      setIsRemoving(false)
    }
  }

  const handleExport = async () => {
    try {
      setIsExporting(true)
      const file = await supervisorService.exportSupervisors({
        semesterId: selectedSemesterId !== 'all' ? selectedSemesterId : undefined,
        keyword: search.trim() || undefined,
        department: deptFilter !== 'all' ? deptFilter : undefined,
        unitType: unitFilter !== 'all' ? unitFilter : undefined,
        status: statusFilter !== 'all' ? statusFilter : undefined,
      })
      saveBlob(file)
      toast.success('Xuất file danh sách GVHD thành công')
    } catch (error: any) {
      if (error?.message) {
        toast.error(error.message)
      }
    } finally {
      setIsExporting(false)
    }
  }

  // Thời điểm khóa từ BE (LocalDateTime ISO) → "HH:mm dd/MM/yyyy"
  const lockedAtText = useMemo(() => {
    if (!lockedAt) return null
    const d = new Date(lockedAt)
    if (Number.isNaN(d.getTime())) return lockedAt
    return d.toLocaleString('vi-VN', {
      hour: '2-digit',
      minute: '2-digit',
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    })
  }, [lockedAt])

  return (
    <div className="space-y-4">
      {/* Thông báo kỳ đã chốt danh sách phân công GVHD: không thêm / loại bỏ GVHD được nữa */}
      {isLocked && (
        <div
          role="status"
          className="flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3"
        >
          <Lock className="w-4 h-4 text-amber-600 mt-0.5 shrink-0" />
          <div className="text-[13px] leading-relaxed text-amber-800">
            <div className="font-semibold">Danh sách phân công GVHD của học kỳ đã được chốt</div>
            <div>
              Không thể loại bỏ giảng viên khỏi danh sách GVHD của kỳ.
              {(lockedByName || lockedAtText) && (
                <>
                  {' '}Khóa
                  {lockedByName ? ` bởi ${lockedByName}` : ''}
                  {lockedAtText ? ` lúc ${lockedAtText}` : ''}.
                </>
              )}{' '}
              Muốn chỉnh sửa, mở khóa ở màn Phân công GVHD.
            </div>
          </div>
        </div>
      )}

      {/* 1. Thanh phía trên: Bộ lọc Năm học & Học kỳ (trái), Nút thao tác (phải) - Không có tiêu đề h1 */}
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <SemesterScopeFilter
          selectedYear={selectedYear}
          selectedSemesterId={selectedSemesterId}
          academicYears={academicYears}
          termsOfYear={termsOfYear}
          isLoading={isLoading}
          onYearChange={(y) => {
            onYearChange(y)
            setPage(0)
          }}
          onSemesterChange={(s) => {
            onSemesterChange(s)
            setPage(0)
          }}
        />

        {/* Nút hành động */}
        <div className="flex items-center gap-2.5 flex-wrap ml-auto">
          <Button
            type="button"
            variant="ghost"
            onClick={() => setImportAdvisorOpen(true)}
            className="h-9 px-4 rounded-lg bg-sky-100 border border-sky-200 text-sky-800 text-[13px] font-semibold hover:bg-sky-200 hover:text-sky-800 transition inline-flex items-center gap-1.5 cursor-pointer"
          >
            <Upload className="w-4 h-4 text-sky-700" />
            <span>Import File</span>
          </Button>

          <Button
            type="button"
            variant="outline"
            disabled={isExporting}
            onClick={handleExport}
            className="h-9 rounded-lg border-slate-300 px-4 text-[13px] font-semibold text-slate-700 shadow-none hover:border-slate-400 hover:bg-slate-50 hover:text-slate-700"
          >
            <Download />
            {isExporting ? 'Đang xuất file...' : 'Export file'}
          </Button>

          <Button
            type="button"
            variant="outline"
            onClick={() => setConfigOpen(true)}
            className="h-9 rounded-lg border-slate-300 px-3.5 text-[13px] font-semibold text-slate-700 shadow-none hover:border-slate-400 hover:bg-slate-50"
          >
            <SlidersHorizontal className="w-4 h-4 text-slate-500 mr-1" />
            Thiết lập hạn mức
          </Button>

          <Button
            type="button"
            onClick={onOpenWorkspace}
            className="h-9 rounded-lg px-4 bg-[#1565C0] hover:bg-[#0D47A1] text-white text-[13px] font-semibold shadow-xs"
          >
            <UserCheck className="w-4 h-4 mr-1.5" />
            Phân công GVHD
          </Button>
        </div>
      </div>

      {/* 2. Thanh tìm kiếm & bộ lọc */}
      <div className="flex flex-wrap gap-3 items-center justify-between">
        <div className="relative flex-1 min-w-[240px]">
          <Search className="pointer-events-none w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <Input
            type="search"
            placeholder="Tìm theo tên giảng viên, email, bộ môn..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value)
              setPage(0)
            }}
            aria-label="Tìm kiếm giảng viên hướng dẫn"
            className="h-9 rounded-lg border-slate-300 bg-white pl-9 pr-3 text-[13px] text-slate-800 shadow-none focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100"
          />
        </div>

        <div className="flex items-center gap-2.5 flex-wrap">
          <Select
            value={deptFilter}
            onChange={(e) => {
              setDeptFilter(e.target.value)
              setPage(0)
            }}
            aria-label="Lọc theo bộ môn"
            className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
            containerClassName="w-auto"
          >
            <option value="all">Tất cả bộ môn</option>
            {majors && majors.length > 0
              ? majors.map((m) => (
                  <option key={m.publicId} value={m.name}>
                    {m.name}
                  </option>
                ))
              : (
                <>
                  <option value="Kỹ thuật phần mềm">Kỹ thuật phần mềm</option>
                  <option value="Hệ thống thông tin">Hệ thống thông tin</option>
                  <option value="Khoa học máy tính">Khoa học máy tính</option>
                  <option value="Mạng & An toàn thông tin">Mạng & An toàn thông tin</option>
                </>
              )}
          </Select>

          <Select
            value={unitFilter}
            onChange={(e) => {
              setUnitFilter(e.target.value as 'all' | 'internal' | 'external')
              setPage(0)
            }}
            aria-label="Lọc theo đơn vị"
            className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
            containerClassName="w-auto"
          >
            <option value="all">Tất cả đơn vị</option>
            <option value="internal">Trong trường</option>
            <option value="external">Ngoài trường</option>
          </Select>

          <Select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as 'all' | 'active' | 'unassigned')
              setPage(0)
            }}
            aria-label="Lọc theo trạng thái phân công"
            className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
            containerClassName="w-auto"
          >
            <option value="all">Tất cả trạng thái</option>
            <option value="active">Đang hướng dẫn</option>
            <option value="unassigned">Chưa phân công</option>
          </Select>
        </div>
      </div>

      {/* 3. Bảng danh sách GVHD 6 cột chuẩn */}
      <div className="bg-white border border-slate-200 rounded-xl shadow-xs overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead className="bg-slate-100 border-b border-slate-200 text-slate-700 font-bold uppercase tracking-wider text-[11px] sticky top-0">
              <tr>
                <th className="py-3 px-3 w-12 text-center">STT</th>
                <th
                  className="py-3 px-2 w-20 text-center"
                  aria-label="Học hàm / Học vị"
                  title="Học hàm / Học vị"
                />
                <th className="py-3 px-4 min-w-[240px]">Giảng viên hướng dẫn</th>
                <th className="py-3 px-4 min-w-[200px]">Đơn vị / Bộ môn</th>
                <th className="py-3 px-4 w-32 text-center">Hạn mức</th>
                <th className="py-3 px-4 w-40 text-left">Đang nhận</th>
                <th className="py-3 px-3 w-24 text-center whitespace-nowrap">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-[13px]">
              {isLoading ? (
                Array.from({ length: 6 }, (_, i) => (
                  <tr key={i}>
                    <td className="py-3.5 px-3 text-center">
                      <Skeleton className="h-4 w-6 mx-auto rounded" />
                    </td>
                    <td className="py-3.5 px-2 text-center">
                      <Skeleton className="h-5 w-12 mx-auto rounded" />
                    </td>
                    <td className="py-3.5 px-4">
                      <div className="flex items-center gap-2.5">
                        <Skeleton className="h-8 w-8 rounded-full shrink-0" />
                        <div className="space-y-1.5 flex-1">
                          <Skeleton className="h-4 w-36" />
                          <Skeleton className="h-3 w-44" />
                        </div>
                      </div>
                    </td>
                    <td className="py-3.5 px-4">
                      <div className="space-y-1.5">
                        <Skeleton className="h-4 w-32" />
                        <Skeleton className="h-4 w-20 rounded" />
                      </div>
                    </td>
                    <td className="py-3.5 px-4 text-center">
                      <Skeleton className="h-7 w-16 mx-auto rounded-md" />
                    </td>
                    <td className="py-3.5 px-4">
                      <Skeleton className="h-5 w-24 rounded" />
                    </td>
                    <td className="py-3.5 px-3 text-center">
                      <Skeleton className="h-7 w-7 mx-auto rounded-lg" />
                    </td>
                  </tr>
                ))
              ) : pagedLecturers.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-12 text-center text-slate-400">
                    Chưa có giảng viên hướng dẫn nào trong học kỳ này.
                  </td>
                </tr>
              ) : (
                pagedLecturers.map((l, idx) => {
                  const assignedCount = l.assigned || 0
                  const pct = Math.min(100, Math.round((assignedCount / l.quota) * 100))
                  const progressColor =
                    assignedCount >= l.quota
                      ? 'bg-amber-500'
                      : assignedCount > 0
                        ? 'bg-emerald-500'
                        : 'bg-slate-300'

                  const initials = getAvatarInitials(l.name)
                  const avatarColor = getAvatarColor(l.name)
                  const isExternal = l.category === 'univ_ext'

                  return (
                    <tr
                      key={l.id}
                      onClick={() => setViewLecturer(l)}
                      className="hover:bg-blue-50/40 transition cursor-pointer group"
                      title="Nhấn vào hàng để xem danh sách sinh viên được phân công"
                    >
                      <td className="py-3.5 px-3 text-center font-bold text-slate-400 text-xs">
                        {currentPage * pageSize + idx + 1}
                      </td>

                      <td className="py-3.5 px-2 text-center">
                        <span className="inline-flex items-center px-1.5 py-0.5 rounded text-xs font-semibold text-slate-700 bg-slate-100/90 border border-slate-200/80">
                          {l.title || '—'}
                        </span>
                      </td>

                      <td className="py-3.5 px-4">
                        <div className="flex items-center gap-2.5">
                          <div
                            className={cn(
                              'w-8 h-8 rounded-full text-white font-bold text-xs flex items-center justify-center shrink-0 shadow-2xs',
                              avatarColor,
                            )}
                          >
                            {initials}
                          </div>
                          <div className="min-w-0">
                            <div className="font-bold text-slate-900 group-hover:text-[#1565C0] transition truncate">
                              {getTeacherPlainName(l.name)}
                            </div>
                            <div className="text-[11.5px] text-slate-400 truncate">{l.email}</div>
                          </div>
                        </div>
                      </td>

                      <td className="py-3.5 px-4">
                        <div className="space-y-1">
                          <div className="font-semibold text-slate-800 text-xs">
                            {l.department || 'Đơn vị ngoài trường'}
                          </div>
                          <div>
                            <span
                              className={cn(
                                'inline-flex items-center px-2 py-0.5 rounded text-[11px] font-medium',
                                isExternal
                                  ? 'text-amber-700 bg-amber-50'
                                  : 'text-sky-600 bg-sky-50',
                              )}
                            >
                              {isExternal ? 'Ngoài trường' : 'Trong trường'}
                            </span>
                          </div>
                        </div>
                      </td>

                      <td className="py-3.5 px-4 text-center whitespace-nowrap">
                        <span className="font-bold text-slate-700 text-xs">{l.quota}</span>{' '}
                        <span className="text-xs text-slate-400 font-medium">SV</span>
                      </td>

                      <td className="py-3.5 px-4 whitespace-nowrap">
                        <div className="w-28">
                          <div className="text-xs font-bold text-slate-700 mb-1">
                            {assignedCount}/{l.quota} SV
                          </div>
                          <div className="w-full h-1.5 bg-slate-100 rounded-full overflow-hidden">
                            <div
                              className={cn('h-full rounded-full transition-all duration-300', progressColor)}
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        </div>
                      </td>

                      <td
                        className="py-3.5 px-3 text-center whitespace-nowrap"
                        onClick={(e) => e.stopPropagation()}
                      >
                        {!isLocked && assignedCount === 0 && (l.pendingRegistrations ?? 0) === 0 ? (
                          <button
                            type="button"
                            onClick={(e) => handleRemove(e, l)}
                            title="Loại bỏ khỏi danh sách GVHD kỳ này"
                            className="w-7 h-7 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 flex items-center justify-center transition mx-auto cursor-pointer"
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        ) : (
                          <button
                            type="button"
                            disabled
                            title={
                              isLocked
                                ? 'Danh sách phân công GVHD đã được chốt, không thể loại bỏ giảng viên'
                                : assignedCount > 0
                                ? 'Không thể loại bỏ giảng viên đang có sinh viên hướng dẫn'
                                : `Không thể loại bỏ: còn ${l.pendingRegistrations} đơn đăng ký đang chờ giảng viên duyệt`
                            }
                            className="w-7 h-7 rounded-lg text-slate-300 cursor-not-allowed flex items-center justify-center mx-auto"
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        )}
                      </td>
                    </tr>
                  )
                })
              )}
            </tbody>
          </table>
        </div>

        {/* 4. Footer phân trang chuẩn */}
        <TablePagination
          data={pagedData}
          disabled={Boolean(isLoading)}
          onPageChange={setPage}
          itemLabel="giảng viên"
          pageSizeOptions={PAGE_SIZE_OPTIONS}
          onPageSizeChange={(size) => {
            setPageSize(size)
            setPage(0)
          }}
        />
      </div>

      {/* Modals */}
      <ImportAdvisorsDialog
        open={importAdvisorOpen}
        onOpenChange={setImportAdvisorOpen}
        semesterId={selectedSemesterId}
        semesterName={currentSemesterName}
        lecturers={lecturers}
        onSuccess={() => {
          queryClient.invalidateQueries({ queryKey: ['supervisors'] })
        }}
      />
      <QuotaConfigModal
        open={configOpen}
        onOpenChange={setConfigOpen}
        semesterId={selectedSemesterId}
      />
      <AssignedStudentsModal
        lecturer={viewLecturer}
        students={students}
        open={Boolean(viewLecturer)}
        onOpenChange={(open) => !open && setViewLecturer(null)}
      />
      <RemoveSupervisorDialog
        lecturer={removeLecturerTarget}
        semesterName={currentSemesterName}
        open={Boolean(removeLecturerTarget)}
        onClose={() => !isRemoving && setRemoveLecturerTarget(null)}
        onConfirm={handleConfirmRemove}
        isPending={isRemoving}
      />
    </div>
  )
}
