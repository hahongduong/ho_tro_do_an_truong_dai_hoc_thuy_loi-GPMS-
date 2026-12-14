import React, { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { useLecturerBasePath } from '@/features/lecturer/layouts'
import {
  ArrowRight,
  Calendar,
  CheckCircle2,
  Clock,
  FileCheck2,
  FileEdit,
  FileText,
  Info,
  LayoutGrid,
  List,
  MapPin,
  XCircle,
} from 'lucide-react'
import { Skeleton } from '@/shared/components/ui'
import { formatDate } from '@/shared/utils'
import { RubricGradingPanel } from './RubricGradingPanel'
import { MeetingLocation } from './MeetingLocation'
import { CommonReviewScheduleDialog } from './CommonReviewScheduleDialog'
import { ReviewScheduleGroups } from './ReviewScheduleGroups'
import { UnsavedChangesDialog } from './UnsavedChangesDialog'
import { useUnsavedChangesGuard } from '../hooks/useUnsavedChangesGuard'
import { useMyCouncilExaminerAssignments } from '../hooks/useExaminerReview'
import type { EvaluationSheetStatus, ExaminerDecision } from '../types'
import { matchesStudentSearch } from '../utils/scoreFormat'
import { SheetStatusBadge, StudentListBody, StudentListCard, StudentListFilter } from './StudentListPanel'

type ReviewFilter = 'all' | 'unsubmitted' | 'submitted'

function renderDecisionBadge(decision: ExaminerDecision | null) {
  if (decision === 'APPROVED') {
    return (
      <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
        <CheckCircle2 size={12} className="text-emerald-500" />
        Đồng ý
      </span>
    )
  }
  if (decision === 'REJECTED') {
    return (
      <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200">
        <XCircle size={12} className="text-rose-500" />
        Không đồng ý
      </span>
    )
  }
  return (
    <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-medium bg-slate-100 text-slate-600 border border-slate-200">
      Chưa quyết định
    </span>
  )
}

function renderSheetStatusBadge(
  status: EvaluationSheetStatus | null,
  score: number | null,
) {
  if (!status) {
    return (
      <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-medium bg-slate-100 text-slate-500 border border-slate-200">
        Chưa chấm
      </span>
    )
  }
  if (status === 'DRAFT') {
    return (
      <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-700 border border-amber-200">
        <span className="w-1.5 h-1.5 rounded-full bg-amber-500" />
        Bản nháp
      </span>
    )
  }
  return (
    <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
      Đã nộp ({score !== null ? `${score.toFixed(1)}đ` : '—'})
    </span>
  )
}

interface CouncilReviewPanelProps {
  councilPublicId: string
  /** Thời gian bảo vệ của Hội đồng đã định dạng */
  timeDisplay: string
  location: string | null
  /** Suất phản biện cần chọn sẵn (mở từ link cũ) */
  initialAssignmentId?: string | null
}

/** Tab Phản biện của Hội đồng: chấm điểm và lịch phản biện cho sinh viên mình được phân công */
export const CouncilReviewPanel: React.FC<CouncilReviewPanelProps> = ({
  councilPublicId,
  timeDisplay,
  location,
  initialAssignmentId = null,
}) => {
  const basePath = useLecturerBasePath()
  const {
    data: assignments,
    isPending,
    isError,
  } = useMyCouncilExaminerAssignments(councilPublicId)

  // Chỉ coi là lỗi khi chưa có dữ liệu: tải lại nền bị lỗi không được gỡ phiếu đang nhập
  const loadFailed = isError && !assignments

  // Top Tabs: 'grading' (Chấm điểm & Phê duyệt) | 'schedule' (Ca hẹn phản biện)
  const [activeMainTab, setActiveMainTab] = useState<'grading' | 'schedule'>('grading')

  // Grading View Mode: 'split' (Rubric master-detail matching Image 1) | 'table' (Bảng danh sách)
  const [gradingLayoutMode, setGradingLayoutMode] = useState<'split' | 'table'>('split')

  // Left List Filter: 'all' | 'unsubmitted' | 'submitted'
  const [filterStatus, setFilterStatus] = useState<ReviewFilter>('all')
  const [searchQuery, setSearchQuery] = useState('')

  // Currently selected assignment for grading in split view
  const [selectedAssignmentId, setSelectedAssignmentId] = useState<string | null>(initialAssignmentId)

  // Dialog xếp lịch chung (không còn xếp lịch riêng từng sinh viên)
  const [isCommonScheduleOpen, setIsCommonScheduleOpen] = useState(false)

  // Statistics
  const totalCount = assignments?.length ?? 0
  const unsubmittedCount = useMemo(() => {
    if (!assignments) return 0
    return assignments.filter((a) => a.sheetStatus !== 'SUBMITTED').length
  }, [assignments])
  const submittedCount = totalCount - unsubmittedCount

  const scheduledCount = useMemo(() => {
    if (!assignments) return 0
    return assignments.filter((a) => a.reviewDate && a.reviewStartTime).length
  }, [assignments])

  // Filtered students
  const filteredAssignments = useMemo(() => {
    if (!assignments) return []
    return assignments.filter((item) => {
      // Lọc trạng thái chấm
      if (filterStatus === 'unsubmitted' && item.sheetStatus === 'SUBMITTED') {
        return false
      }
      if (filterStatus === 'submitted' && item.sheetStatus !== 'SUBMITTED') {
        return false
      }

      return matchesStudentSearch(searchQuery, item)
    })
  }, [assignments, filterStatus, searchQuery])

  // Lấy khung chấm từ phần tử đầu tiên có dữ liệu
  const sampleWithWindow = assignments?.find(
    (a) => a.gradingStartAt && a.gradingCloseAt,
  )
  const gradingWindowText = sampleWithWindow
    ? `Chấm/quyết định từ ${formatDate(sampleWithWindow.gradingStartAt, 'short')} đến ${formatDate(sampleWithWindow.gradingCloseAt, 'short')}`
    : 'Theo dõi mốc thời gian phản biện của học kỳ'

  // Ghi nhớ ngay sinh viên đang hiện: tìm kiếm, lọc hay lưu phiếu không tự đổi sang người khác
  const selected = assignments?.find((a) => a.examinerAssignmentPublicId === selectedAssignmentId)
  const fallback = filteredAssignments[0] ?? assignments?.[0]
  if (!selected && fallback) {
    setSelectedAssignmentId(fallback.examinerAssignmentPublicId)
  }
  const activeAssignment = selected ?? fallback ?? null

  // Phiếu có nội dung chưa lưu: hỏi trước khi rời
  const [isSheetDirty, setIsSheetDirty] = useState(false)
  const [discardCount, setDiscardCount] = useState(0)
  const guard = useUnsavedChangesGuard(isSheetDirty, () => {
    setIsSheetDirty(false)
    // Dựng lại phiếu để bỏ hẳn nội dung chưa lưu
    setDiscardCount((n) => n + 1)
  })

  const selectStudent = (id: string, afterSelect?: () => void) => {
    const run = () => {
      setSelectedAssignmentId(id)
      afterSelect?.()
    }
    if (id === activeAssignment?.examinerAssignmentPublicId && !afterSelect) return
    if (id === activeAssignment?.examinerAssignmentPublicId) run()
    else guard.confirmLeave(run)
  }

  return (
    <div className="space-y-3 w-full">
      {/* Hàng 1: thông tin Hội đồng + khung chấm + lịch tổng hợp */}
      <div className="bg-white border border-slate-200/90 rounded-2xl px-4 py-3 shadow-2xs flex flex-wrap items-center gap-x-6 gap-y-2 text-xs">
        <span className="inline-flex items-center gap-1.5 text-slate-600">
          <Calendar className="w-3.5 h-3.5 text-slate-400" />
          Thời gian bảo vệ:{' '}
          <b className="text-slate-800">
            {timeDisplay === 'Chưa sắp lịch' ? 'Chưa cập nhật' : timeDisplay}
          </b>
        </span>
        <span className="inline-flex items-center gap-1.5 text-slate-600">
          <MapPin className="w-3.5 h-3.5 text-slate-400" />
          Địa điểm: <b className="text-slate-800">{location || 'Chưa cập nhật'}</b>
        </span>
        <div className="ml-auto flex flex-wrap items-center gap-2">
          <span className="inline-flex items-center gap-2 px-3 py-1.5 rounded-xl bg-amber-50 border border-amber-200/80 text-amber-800 font-semibold">
            <Clock className="w-4 h-4 text-amber-600 shrink-0" />
            {gradingWindowText}
          </span>
          <Link
            to={`${basePath}/defense`}
            className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-xl border border-blue-200 bg-white text-[#1565C0] hover:bg-blue-50/60 transition font-semibold shadow-2xs"
          >
            Xem lịch tổng hợp
            <ArrowRight className="w-4 h-4" />
          </Link>
        </div>
      </div>

      {!isPending && !loadFailed && totalCount === 0 ? (
        <div className="bg-white border border-slate-200/90 rounded-2xl py-16 text-center text-xs text-slate-500">
          Bạn không được phân công phản biện sinh viên nào trong Hội đồng này.
        </div>
      ) : (
        <>
      {/* 1. TOP MAIN NAVIGATION TABS matching Image 1 & Image 3 */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        {/* Left 2 Big Tabs */}
        <div className="flex items-center gap-2 bg-slate-100/80 p-1 rounded-2xl w-fit border border-slate-200/80 shadow-2xs">
          <button
            type="button"
            onClick={() => setActiveMainTab('grading')}
            className={`inline-flex items-center gap-2 px-4 py-2.5 rounded-xl text-xs font-bold transition cursor-pointer select-none ${activeMainTab === 'grading'
                ? 'bg-white text-slate-900 shadow-xs border border-slate-200/60'
                : 'text-slate-600 hover:text-slate-900'
              }`}
          >
            <FileCheck2 className="w-4 h-4 text-blue-600" />
            <span>Chấm điểm phản biện</span>
            <span
              className={`px-2 py-0.5 rounded-full text-[11px] font-bold ${activeMainTab === 'grading'
                  ? 'bg-rose-50 text-rose-600 border border-rose-200'
                  : 'bg-slate-200 text-slate-600'
                }`}
            >
              {unsubmittedCount}
            </span>
          </button>

          <button
            type="button"
            onClick={() => guard.confirmLeave(() => setActiveMainTab('schedule'))}
            className={`inline-flex items-center gap-2 px-4 py-2.5 rounded-xl text-xs font-bold transition cursor-pointer select-none ${activeMainTab === 'schedule'
                ? 'bg-white text-slate-900 shadow-xs border border-slate-200/60'
                : 'text-slate-600 hover:text-slate-900'
              }`}
          >
            <Calendar className="w-4 h-4 text-purple-600" />
            <span>Ca hẹn phản biện</span>
            <span
              className={`px-2 py-0.5 rounded-full text-[11px] font-bold ${activeMainTab === 'schedule'
                  ? 'bg-blue-50 text-[#1565C0] border border-blue-200'
                  : 'bg-slate-200 text-slate-600'
                }`}
            >
              {scheduledCount}/{totalCount}
            </span>
          </button>
        </div>

        {/* Đổi kiểu xem: chi tiết Rubric / bảng danh sách */}
        {activeMainTab === 'grading' && !isPending && !loadFailed && (
        <div className="flex items-center gap-1 bg-slate-100 p-0.5 rounded-xl border border-slate-200 text-xs">
          <button
            type="button"
            onClick={() => setGradingLayoutMode('split')}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg font-semibold transition cursor-pointer select-none ${gradingLayoutMode === 'split'
                ? 'bg-white text-[#1565C0] shadow-xs'
                : 'text-slate-600 hover:text-slate-900'
              }`}
            title="Giao diện chi tiết chấm Rubric"
          >
            <LayoutGrid className="w-3.5 h-3.5" />
            <span>Chi tiết Rubric</span>
          </button>

          <button
            type="button"
            onClick={() => guard.confirmLeave(() => setGradingLayoutMode('table'))}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg font-semibold transition cursor-pointer select-none ${gradingLayoutMode === 'table'
                ? 'bg-white text-[#1565C0] shadow-xs'
                : 'text-slate-600 hover:text-slate-900'
              }`}
            title="Bảng danh sách tổng hợp"
          >
            <List className="w-3.5 h-3.5" />
            <span>Bảng danh sách</span>
          </button>
        </div>
        )}
      </div>

      {/* 2. LOADING STATE */}
      {isPending && (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
          <Skeleton className="h-[600px] w-full rounded-2xl" />
          <Skeleton className="h-[600px] w-full md:col-span-2 rounded-2xl" />
        </div>
      )}

      {/* 3. ERROR STATE */}
      {loadFailed && (
        <div className="bg-rose-50 border border-rose-200 text-rose-700 text-xs p-6 rounded-2xl text-center">
          Không thể tải danh sách phản biện của học kỳ này. Vui lòng kiểm tra lại.
        </div>
      )}

      {/* 4. TAB 1: CHẤM ĐIỂM & PHÊ DUYỆT */}
      {!isPending && !loadFailed && activeMainTab === 'grading' && (
        <div className="space-y-4">
          {/* VIEW 1: Split View matching Image 1 & 2 */}
          {gradingLayoutMode === 'split' ? (
            <div className="flex flex-col lg:flex-row gap-5 items-start">
              {/* A. CỘT TRÁI: danh sách sinh viên (dùng chung kiểu với tab Lịch bảo vệ / Chấm điểm) */}
              <div className="w-full lg:w-[360px] xl:w-[390px] shrink-0 bg-white border border-slate-200/90 rounded-2xl shadow-xs flex flex-col overflow-hidden">
                <StudentListFilter<ReviewFilter>
                  options={[
                    { value: 'all', label: 'Tất cả', count: totalCount },
                    { value: 'unsubmitted', label: 'Chưa chấm', count: unsubmittedCount },
                    { value: 'submitted', label: 'Đã chấm', count: submittedCount },
                  ]}
                  value={filterStatus}
                  onChange={setFilterStatus}
                  search={searchQuery}
                  onSearchChange={setSearchQuery}
                />
                <StudentListBody
                  isEmpty={filteredAssignments.length === 0}
                  emptyText="Không tìm thấy sinh viên nào phù hợp."
                >
                  {filteredAssignments.map((st) => (
                    <StudentListCard
                      key={st.examinerAssignmentPublicId}
                      studentName={st.studentName}
                      studentCode={st.studentCode}
                      meta={st.councilName}
                      topicName={st.topicName}
                      selected={
                        activeAssignment?.examinerAssignmentPublicId === st.examinerAssignmentPublicId
                      }
                      onClick={() => selectStudent(st.examinerAssignmentPublicId)}
                      badge={<SheetStatusBadge status={st.sheetStatus} score={st.sheetScore} />}
                      footer={
                        <>
                          <span className="text-slate-500 truncate">
                            GVHD: <b className="text-slate-700">{st.supervisorName || '—'}</b>
                          </span>
                          <span className="px-2 py-0.5 rounded-md text-[10.5px] font-bold border shrink-0 bg-blue-50 text-[#1565C0] border-blue-200">
                            PB {st.examinerOrder}
                          </span>
                        </>
                      }
                    />
                  ))}
                </StudentListBody>
              </div>

              {/* B. RIGHT COLUMN: Rubric & Form Panel matching Image 1 & 2 */}
              <div className="flex-1 min-w-0 bg-white border border-slate-200/90 rounded-2xl p-6 shadow-xs">
                {activeAssignment ? (
                  <RubricGradingPanel
                    key={`${activeAssignment.examinerAssignmentPublicId}-${discardCount}`}
                    assignment={activeAssignment}
                    onDirtyChange={setIsSheetDirty}
                  />
                ) : (
                  <div className="py-24 text-center text-xs text-slate-400 italic">
                    Vui lòng chọn một sinh viên từ danh sách bên trái để chấm điểm.
                  </div>
                )}
              </div>
            </div>
          ) : (
            /* VIEW 2: Full Table View with independent schedules */
            <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
              <div className="overflow-x-auto scrollbar-thin scrollbar-thumb-slate-200">
                {filteredAssignments.length === 0 ? (
                  <div className="py-16 text-center text-xs text-slate-400 italic">
                    <FileText className="w-10 h-10 mx-auto text-slate-300 mb-2" />
                    Không tìm thấy sinh viên nào phù hợp.
                  </div>
                ) : (
                  <table className="w-full text-left text-xs border-collapse">
                    <thead className="bg-slate-100 border-b border-slate-200 text-[11px] font-bold text-slate-700 uppercase tracking-wider">
                      <tr>
                        <th className="py-3 px-3.5 w-10 text-center">STT</th>
                        <th className="py-3 px-3.5 min-w-[160px]">Sinh viên</th>
                        <th className="py-3 px-3.5 min-w-[200px]">Đề tài</th>
                        <th className="py-3 px-3.5 min-w-[130px]">Hội đồng</th>
                        <th className="py-3 px-3.5 min-w-[170px]">Lịch phản biện của tôi</th>
                        <th className="py-3 px-3.5 min-w-[120px] text-center">Quyết định của tôi</th>
                        <th className="py-3 px-3.5 min-w-[110px] text-center">Phiếu của tôi</th>
                        <th className="py-3 px-3.5 min-w-[180px]">GVPB còn lại</th>
                        <th className="py-3 px-3.5 min-w-[100px] text-center">Kết quả chung</th>
                        <th className="py-3 px-3.5 min-w-[160px] text-right">Thao tác</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {filteredAssignments.map((item, idx) => {
                        const hasMySchedule =
                          item.reviewDate &&
                          item.reviewStartTime &&
                          item.reviewEndTime

                        const myScheduleText = hasMySchedule
                          ? `${formatDate(item.reviewDate, 'short')} (${item.reviewStartTime} – ${item.reviewEndTime})`
                          : 'Chưa có lịch'

                        // Co-examiner independent schedule (read-only)
                        const coSchedule = item.coExaminer?.reviewDate && item.coExaminer?.reviewStartTime
                          ? `${formatDate(item.coExaminer.reviewDate, 'short')} (${item.coExaminer.reviewStartTime}${item.coExaminer.reviewEndTime ? `–${item.coExaminer.reviewEndTime}` : ''}) · ${item.coExaminer.reviewLocation || 'Chưa xếp phòng'}`
                          : 'Chưa có lịch'

                        return (
                          <tr
                            key={item.examinerAssignmentPublicId}
                            className="hover:bg-slate-50/70 transition-colors group"
                          >
                            {/* STT */}
                            <td className="py-3 px-3.5 text-center font-medium text-slate-400">
                              {idx + 1}
                            </td>

                            {/* Sinh viên */}
                            <td className="py-3 px-3.5">
                              <div className="font-bold text-slate-900 group-hover:text-[#1565C0] transition-colors">
                                {item.studentName}
                              </div>
                              <div className="text-[11px] text-slate-500 flex items-center gap-1 mt-0.5 font-mono">
                                <span>{item.studentCode}</span>
                                {item.className ? (
                                  <>
                                    <span>·</span>
                                    <span>{item.className}</span>
                                  </>
                                ) : null}
                              </div>
                            </td>

                            {/* Đề tài */}
                            <td className="py-3 px-3.5">
                              <div
                                className="text-slate-800 line-clamp-2 leading-relaxed"
                                title={item.topicName ?? ''}
                              >
                                {item.topicName ?? (
                                  <span className="italic text-slate-400">
                                    Chưa có tên đề tài
                                  </span>
                                )}
                              </div>
                              <div className="mt-1">
                                <span className="inline-block px-1.5 py-0.5 rounded text-[10px] font-bold bg-blue-50 text-[#1565C0] border border-blue-200">
                                  PB {item.examinerOrder}
                                </span>
                              </div>
                            </td>

                            {/* Hội đồng */}
                            <td className="py-3 px-3.5">
                              <div
                                className="font-semibold text-slate-800 line-clamp-2 max-w-[180px]"
                                title={item.councilName}
                              >
                                {item.councilName}
                              </div>
                            </td>

                            {/* Lịch phản biện của tôi */}
                            <td className="py-3 px-3.5">
                              {hasMySchedule ? (
                                <div className="space-y-0.5">
                                  <div className="font-medium text-slate-800 flex items-center gap-1">
                                    <Calendar className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                                    <span>{myScheduleText}</span>
                                  </div>
                                  <div className="text-[11px] text-slate-500 flex items-center gap-1">
                                    <MapPin className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                                    <MeetingLocation
                                      location={item.reviewLocation}
                                      className="truncate max-w-[150px]"
                                    />
                                  </div>
                                </div>
                              ) : (
                                <span className="text-slate-400 italic text-[11px]">
                                  Chưa có lịch
                                </span>
                              )}
                            </td>

                            {/* Quyết định của tôi */}
                            <td className="py-3 px-3.5 text-center whitespace-nowrap">
                              {renderDecisionBadge(item.decision)}
                            </td>

                            {/* Phiếu của tôi */}
                            <td className="py-3 px-3.5 text-center whitespace-nowrap">
                              {renderSheetStatusBadge(
                                item.sheetStatus,
                                item.sheetScore,
                              )}
                            </td>

                            {/* GVPB còn lại (hiển thị CHỈ ĐỌC lịch riêng của họ) */}
                            <td className="py-3 px-3.5">
                              {item.coExaminer ? (
                                <div className="space-y-1">
                                  <div className="font-medium text-slate-800">
                                    {item.coExaminer.academicTitle
                                      ? `${item.coExaminer.academicTitle} `
                                      : ''}
                                    {item.coExaminer.fullName}
                                    <span className="text-slate-400 font-normal text-[11px]">
                                      {' '}(PB {item.coExaminer.examinerOrder})
                                    </span>
                                  </div>
                                  {item.coExaminer.restricted ? (
                                    <span className="text-[10px] text-slate-400 italic">
                                      Kết quả hiện sau khi bạn nộp phiếu
                                    </span>
                                  ) : (
                                    <div className="flex items-center gap-1.5 flex-wrap">
                                      {renderDecisionBadge(item.coExaminer.decision)}
                                      {item.coExaminer.sheetStatus === 'SUBMITTED' ? (
                                        <span className="text-[10px] font-bold text-emerald-700">
                                          {item.coExaminer.sheetScore !== null
                                            ? `${item.coExaminer.sheetScore.toFixed(1)}đ`
                                            : 'Đã nộp'}
                                        </span>
                                      ) : (
                                        <span className="text-[10px] text-slate-400 italic">
                                          Chưa nộp
                                        </span>
                                      )}
                                    </div>
                                  )}
                                  {/* Lịch riêng của coExaminer (CHỈ ĐỌC) */}
                                  <div
                                    className="text-[10.5px] text-slate-500 flex items-center gap-1 truncate max-w-[170px]"
                                    title={`Lịch riêng của GVPB còn lại: ${coSchedule}`}
                                  >
                                    <Info className="w-3 h-3 text-slate-400 shrink-0" />
                                    <span>Lịch: {coSchedule}</span>
                                  </div>
                                </div>
                              ) : (
                                <span className="text-slate-400 italic text-[11px]">
                                  Chưa phân công
                                </span>
                              )}
                            </td>

                            {/* Kết quả chung */}
                            <td className="py-3 px-3.5 text-center">
                              <div className="font-bold text-slate-900">
                                {item.examinerScore !== null
                                  ? item.examinerScore.toFixed(1)
                                  : '—'}
                              </div>
                              <div className="mt-0.5">
                                {item.examinerPassed === true && (
                                  <span className="inline-block px-1.5 py-0.5 rounded text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
                                    Đạt PB
                                  </span>
                                )}
                                {item.examinerPassed === false && (
                                  <span className="inline-block px-1.5 py-0.5 rounded text-[10px] font-bold bg-rose-50 text-rose-700 border border-rose-200">
                                    Không đạt
                                  </span>
                                )}
                                {item.examinerPassed === null && (
                                  <span className="text-[10px] text-slate-400">
                                    Chưa có KQ
                                  </span>
                                )}
                              </div>
                            </td>

                            {/* Thao tác */}
                            <td className="py-3 px-3.5 text-right whitespace-nowrap">
                              <div className="inline-flex items-center gap-1.5 justify-end">
                                <button
                                  type="button"
                                  onClick={() =>
                                    selectStudent(item.examinerAssignmentPublicId, () =>
                                      setGradingLayoutMode('split'),
                                    )
                                  }
                                  className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg text-xs font-semibold bg-[#1565C0] text-white hover:bg-[#0D47A1] transition shadow-xs cursor-pointer active:scale-95"
                                >
                                  <FileEdit className="w-3.5 h-3.5" />
                                  <span>Chấm PB</span>
                                </button>
                              </div>
                            </td>
                          </tr>
                        )
                      })}
                    </tbody>
                  </table>
                )}
              </div>
            </div>
          )}
        </div>
      )}

      {/* 5. TAB 2: CA HẸN PHẢN BIỆN: chỉ còn lịch chung (đã bỏ lịch tuần / hẹn riêng từng sinh viên) */}
      {!isPending && !loadFailed && activeMainTab === 'schedule' && (
        <div className="space-y-4">
          <ReviewScheduleGroups
            assignments={assignments || []}
            onOpenCommonSchedule={() => setIsCommonScheduleOpen(true)}
          />
        </div>
      )}

        </>
      )}

      {/* Chỉ dựng khi mở để mỗi lần mở bắt đầu với danh sách chọn mới */}
      {isCommonScheduleOpen && (
        <CommonReviewScheduleDialog
          councilPublicId={councilPublicId}
          assignments={assignments || []}
          onClose={() => setIsCommonScheduleOpen(false)}
        />
      )}

      <UnsavedChangesDialog open={guard.isAsking} onStay={guard.stay} onDiscard={guard.discard} />
    </div>
  )
}

export default CouncilReviewPanel
