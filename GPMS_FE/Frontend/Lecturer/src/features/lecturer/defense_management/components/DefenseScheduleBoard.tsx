import React, { useMemo, useState } from 'react'
import {
  Calendar,
  CalendarDays,
  ChevronDown,
  ChevronRight,
  Clock,
  Inbox,
  Lock,
  MapPin,
  Pencil,
  PlusCircle,
  Trash2,
  X,
} from 'lucide-react'
import { ConfirmDialog, Skeleton } from '@/shared/components/ui'
import {
  useCouncilDefenseSchedule,
  useScheduleDefenseSlot,
  useUnscheduleDefenseSlot,
  useDeleteDefenseSession,
} from '../hooks/useDefenseSchedule'
import type { CouncilDefenseSchedule, DefenseSlot, DefenseStatus, ScheduleBlockedReason } from '../types'
import { formatDate } from '@/shared/utils'
import {
  formatDateSlash,
  formatDayOfWeekDate,
  formatTimeSlot,
  parseIsoParts,
} from '../utils/defenseDateUtils'
import { ScheduleDefenseSlotDialog } from './ScheduleDefenseSlotDialog'
import { AutoSessionDialog } from './AutoSessionDialog'
import { EditSessionDialog } from './EditSessionDialog'
import { ShiftBadge, StudentListBody, StudentListCard, StudentListFilter } from './StudentListPanel'
import { matchesStudentSearch } from '../utils/scoreFormat'

type ScheduleFilter = 'all' | 'unassigned' | 'assigned'

// Câu thông báo cho từng lý do không xếp được ca (scheduleBlockedReason từ backend)
const BLOCKED_REASON_MESSAGE: Record<ScheduleBlockedReason, string> = {
  NO_PERMISSION:
    'Vai trò của bạn trong Hội đồng không có quyền xếp, sửa và gỡ ca bảo vệ.',
  COUNCIL_NOT_PUBLISHED:
    'Hội đồng chưa được công bố (chưa đủ 5 thành viên), chưa thể xếp ca bảo vệ.',
  DEADLINE_NOT_CONFIGURED:
    'Ngành chưa thiết lập mốc "Thời gian tổ chức Hội đồng bảo vệ" cho học kỳ này, chưa thể xếp ca bảo vệ. Vui lòng liên hệ Trưởng ngành.',
  REVIEW_DEADLINE_NOT_CONFIGURED:
    'Ngành chưa thiết lập mốc "Giảng viên phản biện nộp nhận xét" cho học kỳ này, chưa thể phân ca bảo vệ. Vui lòng liên hệ Trưởng ngành.',
  REVIEW_NOT_ENDED: 'Chưa hết thời gian phản biện, chưa thể phân ca bảo vệ.',
}

// Câu thông báo kèm mốc kết thúc phản biện khi đang trong thời gian phản biện
function blockedMessage(schedule: CouncilDefenseSchedule): string {
  const reason = schedule.scheduleBlockedReason ?? 'NO_PERMISSION'
  if (reason === 'REVIEW_NOT_ENDED' && schedule.reviewEndAt) {
    return `Đang trong thời gian phản biện (đến ${formatDate(schedule.reviewEndAt, 'full')}). Sau thời điểm này Chủ tịch / Thư ký mới phân ca bảo vệ được.`
  }
  return BLOCKED_REASON_MESSAGE[reason]
}

// Trạng thái của sinh viên đủ điều kiện bảo vệ (đã đạt phản biện): chờ xếp ca, đã xếp ca, đã bảo vệ xong.
// ASSIGNED_TO_COUNCIL (chưa có kết quả phản biện) và FAILED_REVIEW (không đạt) bị ẩn khỏi màn hình xếp ca
const ELIGIBLE_DEFENSE_STATUSES = new Set<DefenseStatus>(['READY_FOR_DEFENSE', 'SCHEDULED', 'COMPLETED'])

// Ca bảo vệ hiển thị trên bảng: map từ DefenseSession của BE (id = sessionPublicId)
export interface DefenseShift {
  id: string
  name: string
  date: string // YYYY-MM-DD
  startTime: string // HH:mm
  endTime: string // HH:mm
}

// BE trả LocalTime dạng "HH:mm" hoặc "HH:mm:ss" -> cắt về "HH:mm"
const toHHmm = (time: string): string => time.slice(0, 5)

const toSessionRequest = (shift: DefenseShift) => ({
  name: shift.name,
  sessionDate: shift.date,
  startTime: shift.startTime,
  endTime: shift.endTime,
})

interface DefenseScheduleBoardProps {
  councilPublicId: string
}

export const DefenseScheduleBoard: React.FC<DefenseScheduleBoardProps> = ({
  councilPublicId,
}) => {
  const {
    data: scheduleData,
    isPending,
    isError,
  } = useCouncilDefenseSchedule(councilPublicId)

  // Mutations
  const scheduleSlotMutation = useScheduleDefenseSlot(councilPublicId)
  const unscheduleMutation = useUnscheduleDefenseSlot(councilPublicId)
  const deleteSessionMutation = useDeleteDefenseSession(councilPublicId)

  // State
  const [filterType, setFilterType] = useState<ScheduleFilter>('all')
  const [search, setSearch] = useState('')

  // Dialog state
  const [editingStudent, setEditingStudent] = useState<DefenseSlot | null>(null)
  const [isEditDialogOpen, setIsEditDialogOpen] = useState(false)
  const [isCreateOpen, setIsCreateOpen] = useState(false)
  const [editingShift, setEditingShift] = useState<DefenseShift | null>(null)
  // Ca đang mở chi tiết (mặc định thu gọn)
  const [expandedShiftIds, setExpandedShiftIds] = useState<Set<string>>(new Set())
  // Popup xác nhận gỡ sinh viên / xóa ca (thay cho confirm() của trình duyệt)
  const [pendingConfirm, setPendingConfirm] = useState<{
    title: string
    description: string
    confirmLabel: string
    onConfirm: () => void
  } | null>(null)

  // Xác định ngày mặc định của Hội đồng
  const defaultCouncilDate = useMemo(() => {
    // Chưa tải xong dữ liệu thì chưa xác định ngày (tránh tạo ca theo ngày hôm nay rồi giữ luôn)
    if (!scheduleData) return ''
    if (scheduleData.defenseStartTime) {
      return parseIsoParts(scheduleData.defenseStartTime)?.date ?? ''
    }
    if (scheduleData.deadlineStartAt) {
      return parseIsoParts(scheduleData.deadlineStartAt)?.date ?? ''
    }
    const today = new Date()
    const y = today.getFullYear()
    const m = String(today.getMonth() + 1).padStart(2, '0')
    const d = String(today.getDate()).padStart(2, '0')
    return `${y}-${m}-${d}`
  }, [scheduleData])

  // Ca bảo vệ lưu ở BE (Chủ tịch / Thư ký tạo); không còn ca mặc định Sáng / Chiều / Tối
  const shifts = useMemo<DefenseShift[]>(
    () =>
      (scheduleData?.sessions ?? []).map((s) => ({
        id: s.sessionPublicId,
        name: s.name,
        date: s.sessionDate,
        startTime: toHHmm(s.startTime),
        endTime: toHHmm(s.endTime),
      })),
    [scheduleData?.sessions],
  )

  // Ca chứa sinh viên: chỉ theo sessionPublicId của BE (BE sửa / xóa ca cũng chỉ tác động nhóm này).
  // Không suy ra ca theo giờ: sinh viên chưa gắn ca nằm ở khối "chưa thuộc ca nào"
  const getStudentShiftId = (student: DefenseSlot): string | null =>
    student.defenseStartTime && shifts.some((s) => s.id === student.sessionPublicId)
      ? (student.sessionPublicId ?? null)
      : null

  // Thống kê sinh viên
  // Chỉ giữ sinh viên đủ điều kiện bảo vệ (đã đạt phản biện); bỏ SV chưa có kết quả / không đạt phản biện
  const allStudents = (scheduleData?.students ?? []).filter((s) =>
    ELIGIBLE_DEFENSE_STATUSES.has(s.defenseStatus),
  )
  const unassignedStudents = allStudents.filter((s) => !s.defenseStartTime)
  const assignedStudents = allStudents.filter((s) => Boolean(s.defenseStartTime))

  // Danh sách sinh viên hiển thị theo bộ lọc; sinh viên đã xếp ca luôn nằm cuối danh sách
  const filteredStudents = (() => {
    if (filterType === 'unassigned') return unassignedStudents
    if (filterType === 'assigned') return assignedStudents
    return [...unassignedStudents, ...assignedStudents]
  })().filter((s) => matchesStudentSearch(search, s))

  // Sinh viên đã có giờ nhưng chưa gắn với ca nào đang có (dữ liệu cũ)
  const orphanStudents = assignedStudents.filter((s) => getStudentShiftId(s) === null)

  // Xếp / chuyển 1 sinh viên vào ca: giờ bảo vệ lấy theo ca (BE tự đặt), sinh viên cùng ca chung giờ
  const handleMoveStudent = (student: DefenseSlot, shift: DefenseShift) => {
    if (!student.canSchedule || student.sessionPublicId === shift.id) return

    // Sinh viên đã có số thứ tự thì giữ; sinh viên mới lấy số nhỏ nhất chưa ai dùng trong Hội đồng
    const usedOrders = new Set(allStudents.map((s) => s.slotOrder))
    let slotOrder = student.slotOrder
    if (!slotOrder) {
      slotOrder = 1
      while (usedOrders.has(slotOrder)) slotOrder++
    }

    scheduleSlotMutation.mutate({
      defenseAssignmentPublicId: student.defenseAssignmentPublicId,
      data: {
        slotOrder,
        room: student.room || scheduleData?.location || null,
        sessionPublicId: shift.id,
      },
    })
  }

  const toggleShift = (shiftId: string) =>
    setExpandedShiftIds((prev) => {
      const next = new Set(prev)
      if (next.has(shiftId)) next.delete(shiftId)
      else next.add(shiftId)
      return next
    })

  // Gỡ 1 sinh viên khỏi ca
  const handleRemoveStudentFromShift = (student: DefenseSlot) => {
    if (!scheduleData?.canSchedule || !student.canUnschedule) return
    setPendingConfirm({
      title: 'Gỡ ca bảo vệ',
      description: `Xác nhận gỡ ca bảo vệ của sinh viên ${student.studentName} (${student.studentCode})?`,
      confirmLabel: 'Gỡ ca',
      onConfirm: () =>
        unscheduleMutation.mutate(student.defenseAssignmentPublicId, {
          onSettled: () => setPendingConfirm(null),
        }),
    })
  }

  // Xóa ca (BE gỡ sinh viên trong ca về Chưa xếp ca rồi xóa ca)
  const handleDeleteShift = (shift: DefenseShift) => {
    const studentCount = allStudents.filter((s) => getStudentShiftId(s) === shift.id).length
    setPendingConfirm({
      title: 'Xóa ca bảo vệ',
      description:
        studentCount > 0
          ? `Ca "${shift.name}" đang có ${studentCount} sinh viên. Xóa ca sẽ gỡ các sinh viên này về Chưa xếp ca. Tiếp tục?`
          : `Xóa ca "${shift.name}"?`,
      confirmLabel: 'Xóa ca',
      onConfirm: () =>
        deleteSessionMutation.mutate(shift.id, { onSettled: () => setPendingConfirm(null) }),
    })
  }

  // Loading skeleton
  if (isPending) {
    return (
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
        <div className="lg:col-span-4 xl:col-span-3.5 bg-white border border-slate-200 rounded-2xl p-4 space-y-3">
          <Skeleton className="h-8 w-full rounded-xl" />
          <Skeleton className="h-24 w-full rounded-xl" />
          <Skeleton className="h-24 w-full rounded-xl" />
        </div>
        <div className="lg:col-span-8 xl:col-span-8.5 bg-white border border-slate-200 rounded-2xl p-4 space-y-4">
          <Skeleton className="h-10 w-full rounded-xl" />
          <Skeleton className="h-40 w-full rounded-2xl" />
          <Skeleton className="h-40 w-full rounded-2xl" />
        </div>
      </div>
    )
  }

  if (isError || !scheduleData) {
    return (
      <div className="bg-rose-50 border border-rose-200 text-rose-700 text-xs p-6 rounded-2xl">
        Không thể tải thông tin lịch bảo vệ của Hội đồng. Vui lòng kiểm tra lại quyền hạn hoặc thử lại sau.
      </div>
    )
  }

  const canEdit = scheduleData.canSchedule

  // Sinh viên chưa gắn ca (kể cả đã có giờ cũ nhưng Hội đồng chưa chấm): dùng cho chia tự động
  const autoCandidates = allStudents.filter((s) => s.canAutoAssign)

  // Ô chọn ca: "Chuyển ca" cho sinh viên đã có giờ, "Xếp vào ca" cho sinh viên chưa có ca
  const renderSessionSelect = (
    student: DefenseSlot,
    currentShiftId: string | null,
    label: 'Chuyển ca' | 'Xếp vào ca' = 'Chuyển ca',
  ) => {
    const isMove = label === 'Chuyển ca'
    const targets = shifts.filter((shift) => shift.id !== currentShiftId)
    const reason = !student.canSchedule
      ? isMove
        ? 'Không đổi được ca: sinh viên đã hoàn tất bảo vệ hoặc không còn đủ điều kiện'
        : 'Chưa xếp được ca: sinh viên chưa đủ điều kiện bảo vệ'
      : targets.length === 0
        ? isMove
          ? 'Chưa có ca khác để chuyển'
          : 'Chưa có ca nào, hãy tạo ca trước'
        : null
    return (
      <select
        aria-label={`${label} - ${student.studentName}`}
        title={reason ?? (isMove ? 'Chuyển sinh viên sang ca khác' : 'Xếp sinh viên vào một ca')}
        disabled={reason !== null || scheduleSlotMutation.isPending}
        value=""
        onChange={(e) => {
          const target = shifts.find((shift) => shift.id === e.target.value)
          if (target) handleMoveStudent(student, target)
        }}
        className="h-7 max-w-[130px] rounded-lg border border-slate-200 bg-white px-1.5 text-[11px] font-bold text-[#1565C0] cursor-pointer disabled:cursor-not-allowed disabled:text-slate-400"
      >
        <option value="">{label}</option>
        {targets.map((shift) => (
          <option key={shift.id} value={shift.id}>
            {shift.name} · {formatTimeSlot(shift.startTime)}
          </option>
        ))}
      </select>
    )
  }
  const isOperating =
    scheduleSlotMutation.isPending ||
    unscheduleMutation.isPending ||
    deleteSessionMutation.isPending

  return (
    <div className="space-y-4">
      {/* Banner chỉ xem: hiện đúng lý do backend trả về */}
      {!canEdit && (
        <div className="p-3 bg-amber-50 border border-amber-200 rounded-xl text-xs text-amber-800 flex items-center gap-2">
          <Lock className="w-4 h-4 text-amber-600 shrink-0" />
          <span>
            <strong>Chế độ chỉ xem:</strong>{' '}
            {blockedMessage(scheduleData)}
          </span>
        </div>
      )}

      {/* Grid 2 Cột chuẩn mock hoiDong.js */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 h-full min-h-0">
        {/* ========================================== */}
        {/* CỘT TRÁI: Danh sách sinh viên & Bộ lọc     */}
        {/* ========================================== */}
        <div className="lg:col-span-4 xl:col-span-3.5 bg-white border border-slate-200/90 rounded-2xl shadow-xs flex flex-col overflow-hidden min-h-[560px]">
          <StudentListFilter<ScheduleFilter>
            options={[
              { value: 'all', label: 'Tất cả', count: allStudents.length },
              { value: 'unassigned', label: 'Chưa xếp', count: unassignedStudents.length },
              { value: 'assigned', label: 'Đã xếp', count: assignedStudents.length },
            ]}
            value={filterType}
            onChange={setFilterType}
            search={search}
            onSearchChange={setSearch}
          />

          <StudentListBody
            isEmpty={filteredStudents.length === 0}
            emptyText={
              search.trim() ? 'Không tìm thấy sinh viên nào phù hợp.' : 'Không có sinh viên nào trong mục này.'
            }
          >
            {filteredStudents.map((sv) => {
              const isAssigned = Boolean(sv.defenseStartTime)
              const timeParts = parseIsoParts(sv.defenseStartTime)
              const shiftLabel = isAssigned
                ? (shifts.find((shift) => shift.id === getStudentShiftId(sv))?.name ??
                  (timeParts ? `Chưa thuộc ca · ${formatTimeSlot(timeParts.time)}` : 'Đã xếp ca'))
                : null
              return (
                <StudentListCard
                  key={sv.defenseAssignmentPublicId}
                  studentName={sv.studentName}
                  studentCode={sv.studentCode}
                  meta={scheduleData.name}
                  topicName={sv.topicName}
                  footer={
                    <>
                      <span className="text-slate-500 truncate">
                        GVHD: <b className="text-slate-700">{sv.supervisorName || '—'}</b>
                      </span>
                      {!isAssigned && canEdit ? (
                        renderSessionSelect(sv, null, 'Xếp vào ca')
                      ) : (
                        <ShiftBadge label={shiftLabel} />
                      )}
                    </>
                  }
                />
              )
            })}
          </StudentListBody>
        </div>

        {/* ========================================== */}
        {/* CỘT PHẢI: Quản lý Ca & Danh sách SV theo Ca*/}
        {/* ========================================== */}
        <div className="lg:col-span-8 xl:col-span-8.5 bg-white border border-slate-200/90 rounded-2xl shadow-xs flex flex-col overflow-hidden min-h-[560px]">
          {/* Header Cột Phải: Thông tin Hội đồng + Nút Tạo ca */}
          <div className="px-5 py-3.5 border-b border-slate-100 bg-white flex flex-wrap items-center justify-between gap-3 shrink-0">
            {/* Thông tin HĐ */}
            <div className="flex items-center flex-wrap gap-2 text-xs text-slate-600">
              <div className="flex items-center gap-1.5 font-extrabold text-slate-900 text-[13px]">
                <Calendar className="w-4 h-4 text-[#1565C0]" />
                <span>{scheduleData.name}</span>
              </div>
              <span className="text-slate-300">·</span>
              <div className="flex items-center gap-1 font-semibold text-slate-600">
                <CalendarDays className="w-3.5 h-3.5 text-slate-400" />
                <span>
                  {formatDateSlash(scheduleData.defenseStartTime) || 'Chưa cập nhật'} -{' '}
                  {formatDateSlash(scheduleData.defenseEndTime) ||
                    formatDateSlash(scheduleData.deadlineEndAt) ||
                    'Chưa cập nhật'}
                </span>
              </div>
              <span className="text-slate-300">·</span>
              <div className="flex items-center gap-1 font-semibold text-slate-600">
                <MapPin className="w-3.5 h-3.5 text-rose-500" />
                <span>
                  {scheduleData.location || 'Chưa cập nhật phòng'}
                </span>
              </div>
            </div>

            {/* Tạo ca bảo vệ (tự chia sinh viên) */}
            {canEdit && (
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setIsCreateOpen(true)}
                  disabled={isOperating}
                  className="h-8.5 px-3.5 rounded-xl bg-[#1565C0] hover:bg-[#0D47A1] text-white text-xs font-bold cursor-pointer inline-flex items-center gap-1.5 transition shadow-xs disabled:opacity-50"
                >
                  <PlusCircle className="w-4 h-4" />
                  <span>Tạo ca bảo vệ</span>
                </button>
              </div>
            )}
          </div>

          {/* Danh sách các Ca bảo vệ (Scrollable) */}
          <div className="flex-1 overflow-y-auto p-4 sm:p-5 space-y-4 min-h-0 max-h-[720px] scrollbar-thin scrollbar-thumb-slate-200">
            {shifts.length === 0 && (
              <div className="border-2 border-dashed border-slate-200 rounded-2xl p-8 text-center text-slate-400 text-xs flex flex-col items-center gap-2">
                <Clock className="w-5 h-5 text-slate-300" />
                <span>
                  Hội đồng chưa có ca bảo vệ nào.
                  {canEdit && (
                    <>
                      {' '}Bấm <b>[Tạo ca bảo vệ]</b>, hệ thống sẽ chia ca và xếp sinh viên tự động.
                    </>
                  )}
                </span>
              </div>
            )}

            {/* Sinh viên đã xếp giờ nhưng chưa thuộc ca nào (xếp trước khi có ca / ca đã đổi giờ) */}
            {orphanStudents.length > 0 && (
              <div className="bg-amber-50/60 border border-amber-200 rounded-2xl p-4 space-y-2">
                <div className="text-xs font-bold text-amber-800">
                  {orphanStudents.length} sinh viên đã có giờ nhưng chưa thuộc ca nào — chọn "Chuyển ca", hoặc bấm "Tạo ca bảo vệ" để chia vào ca mới (giờ sẽ đổi theo ca):
                </div>
                <div className="flex flex-wrap gap-2">
                  {orphanStudents.map((sv) => {
                    const startParts = parseIsoParts(sv.defenseStartTime)
                    return (
                      <span
                        key={sv.defenseAssignmentPublicId}
                        className="px-2 py-1 rounded-lg bg-white border border-amber-200 text-[11.5px] text-slate-700"
                      >
                        <b>{sv.studentName}</b> ({sv.studentCode})
                        {startParts && ` · ${formatDateSlash(startParts.date)} ${formatTimeSlot(startParts.time)}`}
                        {canEdit && <span className="ml-2">{renderSessionSelect(sv, null)}</span>}
                        {canEdit && sv.canUnschedule && (
                          <button
                            type="button"
                            onClick={() => handleRemoveStudentFromShift(sv)}
                            disabled={isOperating}
                            aria-label={`Gỡ lịch - ${sv.studentName}`}
                            title="Gỡ lịch bảo vệ"
                            className="ml-1 w-6 h-6 rounded-md hover:bg-rose-100 text-slate-400 hover:text-rose-600 inline-flex items-center justify-center align-middle cursor-pointer disabled:opacity-40"
                          >
                            <X className="w-3.5 h-3.5" />
                          </button>
                        )}
                      </span>
                    )
                  })}
                </div>
              </div>
            )}

            {shifts.map((shift) => {
              const shiftStudents = allStudents
                .filter((s) => getStudentShiftId(s) === shift.id)
                .sort((a, b) => (a.slotOrder ?? 0) - (b.slotOrder ?? 0))

              const isExpanded = expandedShiftIds.has(shift.id)
              const iconEl = <Clock className="w-4.5 h-4.5 text-[#1565C0]" />
              const iconBgClass = 'bg-sky-50 border-sky-200'

              return (
                <div
                  key={shift.id}
                  data-testid={`session-${shift.id}`}
                  className="bg-white border border-slate-200 rounded-2xl shadow-2xs overflow-hidden"
                >
                  {/* Top bar của Ca */}
                  <div className="px-4 sm:px-5 py-3.5 bg-slate-50/70 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
                    {/* Tên ca, ngày, giờ bắt đầu, số SV; bấm để xem chi tiết */}
                    <button
                      type="button"
                      onClick={() => toggleShift(shift.id)}
                      aria-expanded={isExpanded}
                      className="flex items-center gap-3 text-left cursor-pointer min-w-0"
                    >
                      {isExpanded ? (
                        <ChevronDown className="w-4 h-4 text-slate-400 shrink-0" />
                      ) : (
                        <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
                      )}
                      <div
                        className={`w-9 h-9 rounded-xl border ${iconBgClass} flex items-center justify-center font-bold text-sm shrink-0`}
                      >
                        {iconEl}
                      </div>
                      <div>
                        <div className="font-extrabold text-[13.5px] text-slate-900">
                          {shift.name}
                        </div>
                        <div className="text-[11.5px] text-slate-600 font-medium">
                          {formatDayOfWeekDate(shift.date)} · Bắt đầu {formatTimeSlot(shift.startTime)} ·{' '}
                          <b>{shiftStudents.length} SV</b>
                        </div>
                      </div>
                    </button>

                    {/* Hành động: Sửa ca & Xóa ca */}
                    {canEdit && (
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => setEditingShift(shift)}
                          disabled={isOperating}
                          className="h-8.5 px-3 rounded-xl border border-slate-200 hover:border-[#1565C0]/50 hover:bg-blue-50 text-[#1565C0] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer transition disabled:opacity-40"
                          aria-label={`Sửa giờ ${shift.name}`}
                        >
                          <Pencil className="w-3.5 h-3.5" />
                          <span>Sửa giờ ca</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDeleteShift(shift)}
                          disabled={isOperating}
                          className="w-8.5 h-8.5 rounded-xl border border-slate-200 hover:border-rose-300 hover:bg-rose-50 text-slate-400 hover:text-rose-600 flex items-center justify-center cursor-pointer transition disabled:opacity-40"
                          title="Xóa ca này"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    )}
                  </div>

                  {/* Danh sách sinh viên của Ca */}
                  {isExpanded && (
                  <div className="p-3.5 sm:p-4">
                    {shiftStudents.length === 0 ? (
                      <div className="border-2 border-dashed border-slate-200 rounded-xl p-6 text-center text-slate-400 text-xs flex items-center justify-center gap-2">
                        <Inbox className="w-4 h-4 text-slate-300" />
                        <span>
                          Chưa có SV nào. Dùng <b>[Chuyển ca]</b> ở ca khác hoặc{' '}
                          <b>[Xếp vào ca]</b> ở danh sách bên trái.
                        </span>
                      </div>
                    ) : (
                      <div className="space-y-2">
                        {shiftStudents.map((sv, sIdx) => {
                          return (
                            <div
                              key={sv.defenseAssignmentPublicId}
                              className="bg-slate-50 border border-slate-200/90 rounded-xl p-3 flex items-center justify-between gap-3 hover:bg-white hover:border-[#1565C0] hover:shadow-2xs transition group"
                            >
                              <div className="flex items-center gap-3 min-w-0">
                                <span className="w-6 h-6 rounded-lg bg-blue-100 text-[#1565C0] text-xs font-extrabold flex items-center justify-center shrink-0">
                                  {sv.slotOrder ?? sIdx + 1}
                                </span>
                                <div className="min-w-0">
                                  <div className="flex items-center gap-2 flex-wrap">
                                    <span className="font-extrabold text-[13px] text-slate-900 truncate">
                                      {sv.studentName}
                                    </span>
                                    <span className="font-mono text-xs text-slate-500 shrink-0">
                                      ({sv.studentCode})
                                    </span>
                                    {sv.room && (
                                      <span className="px-1.5 py-0.5 rounded bg-slate-100 text-slate-600 text-[10.5px] border border-slate-200">
                                        {sv.room}
                                      </span>
                                    )}
                                  </div>
                                  <div
                                    className="text-[11.5px] text-slate-600 truncate mt-0.5"
                                    title={sv.topicName ?? ''}
                                  >
                                    {sv.topicName || 'Chưa có tên đề tài'}{' '}
                                    <span className="text-slate-400">
                                      · GVHD: {sv.supervisorName || '—'}
                                    </span>
                                  </div>
                                </div>
                              </div>

                              {/* Hành động chuyển ca, sửa & gỡ */}
                              {canEdit && (
                                <div className="flex items-center gap-1 shrink-0">
                                  {renderSessionSelect(sv, sv.sessionPublicId ?? null)}
                                  <button
                                    type="button"
                                    onClick={() => {
                                      setEditingStudent(sv)
                                      setIsEditDialogOpen(true)
                                    }}
                                    className="w-7 h-7 rounded-lg hover:bg-blue-50 text-slate-400 hover:text-[#1565C0] flex items-center justify-center cursor-pointer transition"
                                    title="Sửa ca bảo vệ"
                                  >
                                    <Pencil className="w-3.5 h-3.5" />
                                  </button>
                                  {sv.canUnschedule && (
                                    <button
                                      type="button"
                                      onClick={() =>
                                        handleRemoveStudentFromShift(sv)
                                      }
                                      className="w-7 h-7 rounded-lg hover:bg-rose-100 text-slate-400 hover:text-rose-600 flex items-center justify-center cursor-pointer transition"
                                      title="Gỡ khỏi ca"
                                    >
                                      <X className="w-4 h-4" />
                                    </button>
                                  )}
                                </div>
                              )}
                            </div>
                          )
                        })}
                      </div>
                    )}
                  </div>
                  )}
                </div>
              )
            })}
          </div>
        </div>
      </div>

      <ConfirmDialog
        open={pendingConfirm !== null}
        title={pendingConfirm?.title ?? ''}
        description={pendingConfirm?.description ?? ''}
        confirmLabel={pendingConfirm?.confirmLabel}
        isPending={unscheduleMutation.isPending || deleteSessionMutation.isPending}
        onConfirm={() => pendingConfirm?.onConfirm()}
        onCancel={() => setPendingConfirm(null)}
      />

      {/* Modal Sửa ca bảo vệ cho sinh viên */}
      <ScheduleDefenseSlotDialog
        open={isEditDialogOpen}
        onOpenChange={setIsEditDialogOpen}
        councilPublicId={councilPublicId}
        student={editingStudent}
        sessions={shifts}
        defaultRoom={scheduleData.location}
      />

      {isCreateOpen && (
        <AutoSessionDialog
          councilPublicId={councilPublicId}
          students={autoCandidates}
          existingSessions={shifts.map(toSessionRequest)}
          councilStartTime={scheduleData.defenseStartTime}
          councilEndTime={scheduleData.defenseEndTime}
          defaultDate={defaultCouncilDate}
          onClose={() => setIsCreateOpen(false)}
        />
      )}

      {editingShift && (
        <EditSessionDialog
          councilPublicId={councilPublicId}
          sessionPublicId={editingShift.id}
          initial={toSessionRequest(editingShift)}
          otherSessions={shifts.filter((shift) => shift.id !== editingShift.id).map(toSessionRequest)}
          councilStartTime={scheduleData.defenseStartTime}
          councilEndTime={scheduleData.defenseEndTime}
          studentCount={allStudents.filter((s) => s.sessionPublicId === editingShift.id).length}
          onClose={() => setEditingShift(null)}
        />
      )}
    </div>
  )
}
