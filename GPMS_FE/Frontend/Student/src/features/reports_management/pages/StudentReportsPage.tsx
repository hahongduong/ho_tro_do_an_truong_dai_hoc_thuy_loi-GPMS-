import { useMemo, useState } from 'react'
import {
  AlertTriangle,
  BookOpenCheck,
  ChevronDown,
  ClipboardCheck,
  Clock,
  FileX,
  Upload,
} from 'lucide-react'
import { useMyInfo } from '@/features/auth'
import { useCurrentSemester, useSemesters } from '@/features/registration_management'
import { Skeleton } from '@/shared/components/ui'
import { cn, formatDate, formatStudentDocumentDisplayName } from '@/shared/utils'
import { DefenseRevisionSection } from '../components/DefenseRevisionSection'
import { SubmitReportModal } from '../components/SubmitReportModal'
import { useMyFinalReport, useSubmitFinalReport } from '../hooks/useReportsManagement'
import { extractReportFileName, isSafeReportFileUrl } from '../services/reports.service'
import type { FinalReportStatus } from '../types/reports.types'
import {
  formatReportDeadlineName,
  getFinalReportSubmitState,
  getReportDeadlineBoxDisplay,
  isOutlineApprovedForFinalReport,
} from '../utils/reportDeadline'

const selectClass =
  'h-10 w-full appearance-none rounded-lg border border-slate-200 bg-white pl-3 pr-10 text-[13px] font-bold text-slate-800 outline-none transition focus:border-blue-400 focus:ring-2 focus:ring-blue-100 disabled:cursor-not-allowed disabled:bg-slate-100 cursor-pointer'

const selectChevronClass =
  'pointer-events-none absolute right-4 top-1/2 -translate-y-1/2 text-slate-500'

const FINAL_REPORT_STATUS_STYLE: Record<
  FinalReportStatus,
  { label: string; badgeClassName: string }
> = {
  APPROVED: {
    label: 'Đã duyệt đạt',
    badgeClassName: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  },
  REQUEST_CHANGES: {
    label: 'Yêu cầu chỉnh sửa',
    badgeClassName: 'bg-amber-50 text-amber-700 border-amber-200',
  },
  REJECTED: {
    label: 'Không đạt',
    badgeClassName: 'bg-rose-50 text-rose-700 border-rose-200',
  },
  PENDING: {
    label: 'Đã nộp, chờ nhận xét',
    badgeClassName: 'bg-blue-50 text-[#1565C0] border-blue-200',
  },
}

function renderStatusBadge(
  status: FinalReportStatus,
  statusDescription?: string | null,
  reviewedAt?: string | null,
) {
  const config = FINAL_REPORT_STATUS_STYLE[status] ?? FINAL_REPORT_STATUS_STYLE.PENDING
  return (
    <div className="flex flex-col items-start gap-1">
      <span
        className={cn(
          'inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold border',
          config.badgeClassName,
        )}
      >
        {statusDescription || config.label}
      </span>
      {reviewedAt && (
        <span className="text-[11px] text-slate-500 font-medium">
          {formatDate(reviewedAt, 'full')}
        </span>
      )}
    </div>
  )
}

function renderFileLink(
  fileUrl: string | null | undefined,
  fallbackName: string,
  title: string,
  displayNameOverride?: string | null,
) {
  if (!fileUrl) return <span className="text-slate-400">Chưa có</span>
  const fileName = displayNameOverride?.trim() || extractReportFileName(fileUrl, fallbackName)
  if (!isSafeReportFileUrl(fileUrl)) {
    return <span className="font-medium text-slate-800 break-all">{fileName}</span>
  }
  return (
    <a
      href={fileUrl}
      target="_blank"
      rel="noopener noreferrer"
      className="hover:text-[#1565C0] hover:underline font-medium text-slate-800 break-all"
      title={title}
    >
      {fileName}
    </a>
  )
}

export default function StudentReportsPage() {
  const { data: user } = useMyInfo({ enabled: false })
  // 0. Bộ lọc Năm học & Học kỳ (giống màn hình đăng ký GVHD & đề cương)
  const { data: semester } = useCurrentSemester()
  const { data: semesters = [], isLoading: isLoadingSemesters } = useSemesters()

  const semesterOptions = useMemo(() => {
    if (
      semester &&
      !semesters.some((item) => item.publicId === semester.publicId)
    ) {
      return [semester, ...semesters]
    }
    return semesters
  }, [semester, semesters])

  const [userSelectedYear, setUserSelectedYear] = useState<string | null>(null)
  const [userSelectedSemesterId, setUserSelectedSemesterId] = useState<
    string | null
  >(null)

  const academicYears = useMemo(
    () =>
      Array.from(
        new Set(
          semesterOptions.map((item) => item.academicYear).filter(Boolean),
        ),
      ),
    [semesterOptions],
  )

  const selectedSemester = useMemo(() => {
    if (userSelectedSemesterId) {
      const matched = semesterOptions.find(
        (item) => item.publicId === userSelectedSemesterId,
      )
      if (matched) return matched
    }
    return semester ?? semesterOptions[0] ?? null
  }, [userSelectedSemesterId, semesterOptions, semester])

  const selectedAcademicYear =
    userSelectedYear && academicYears.includes(userSelectedYear)
      ? userSelectedYear
      : (selectedSemester?.academicYear ?? academicYears[0] ?? '')

  const termsOfYear = useMemo(() => {
    if (!selectedAcademicYear) return semesterOptions
    const filtered = semesterOptions.filter(
      (item) => item.academicYear === selectedAcademicYear,
    )
    return filtered.length > 0 ? filtered : semesterOptions
  }, [semesterOptions, selectedAcademicYear])

  const selectedSemesterPublicId = selectedSemester?.publicId ?? ''
  const semesterPublicId = selectedSemesterPublicId || undefined
  const isCurrentSemester =
    !semester?.publicId ||
    !semesterPublicId ||
    semesterPublicId === semester.publicId

  const { data: reportData, isPending, isError } = useMyFinalReport(semesterPublicId)
  const submitReportMutation = useSubmitFinalReport()
  const [submitModalOpen, setSubmitModalOpen] = useState(false)

  const submitState = getFinalReportSubmitState(reportData)
  const deadlineBox = getReportDeadlineBoxDisplay(reportData)
  const canSubmit =
    isCurrentSemester && !isPending && !isError && submitState.canSubmit

  const hasTopic = Boolean(reportData?.topicPublicId)
  const isDisqualified = reportData?.topicStatus === 'DISQUALIFIED'
  const isOutlinePending =
    hasTopic &&
    reportData?.topicStatus === 'IN_PROGRESS' &&
    !isOutlineApprovedForFinalReport(reportData)
  const histories = reportData?.histories ?? []
  const hasSubmittedBefore = Boolean(reportData?.publicId) || histories.length > 0
  const progressReport = reportData?.progressReport ?? null
  const studentName = reportData?.studentName || user?.name?.trim()
  const reportDisplayFileName = formatStudentDocumentDisplayName(studentName, 'report')
  const trackingDisplayFileName = formatStudentDocumentDisplayName(studentName, 'tracking')
  const plagiarismDisplayFileName = formatStudentDocumentDisplayName(studentName, 'plagiarism')

  const handleAcademicYearChange = (nextAcademicYear: string) => {
    if (nextAcademicYear === selectedAcademicYear) return
    const termsInYear = semesterOptions.filter(
      (item) => item.academicYear === nextAcademicYear,
    )
    const nextSemester =
      termsInYear.find((item) => item.publicId === semester?.publicId) ??
      termsInYear[0]

    setUserSelectedYear(nextAcademicYear)
    setUserSelectedSemesterId(nextSemester?.publicId ?? null)
    setSubmitModalOpen(false)
  }

  const handleSemesterChange = (nextSemesterPublicId: string) => {
    const matched = semesterOptions.find(
      (item) => item.publicId === nextSemesterPublicId,
    )
    if (matched?.academicYear) {
      setUserSelectedYear(matched.academicYear)
    }
    setUserSelectedSemesterId(nextSemesterPublicId)
    setSubmitModalOpen(false)
  }

  const handleSubmitReport = async (file: File) => {
    await submitReportMutation.mutateAsync(file)
    setSubmitModalOpen(false)
  }

  return (
    <div className="w-full max-w-full space-y-5">
      {/* 0. Nộp lại báo cáo sau bảo vệ (chỉ hiện khi Hội đồng yêu cầu chỉnh sửa) */}
      <DefenseRevisionSection />

      {/* 1. Khối bộ lọc, hạn nộp báo cáo & thông tin đề tài / nút nộp */}
      <div className="rounded-xl border border-slate-200/90 bg-white shadow-xs">
        {/* Tầng 1: Bộ lọc năm học / học kỳ + ô hạn nộp báo cáo (giống Hạn đăng ký) */}
        <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-3 px-4 sm:px-5 py-3.5 border-b border-slate-100">
          <div className="flex flex-wrap items-center gap-3">
            {/* Lọc theo năm học */}
            <div className="relative w-40">
              <select
                id="report-academic-year"
                aria-label="Năm học"
                value={selectedAcademicYear}
                onChange={(event) => handleAcademicYearChange(event.target.value)}
                disabled={isLoadingSemesters || academicYears.length === 0}
                className={selectClass}
              >
                {academicYears.length === 0 ? (
                  <option value="">Chưa có năm học</option>
                ) : (
                  academicYears.map((year) => (
                    <option key={year} value={year}>
                      {year.replace('-', '–')}
                    </option>
                  ))
                )}
              </select>
              <ChevronDown size={16} className={selectChevronClass} />
            </div>

            {/* Lọc theo học kỳ */}
            <div className="relative w-40">
              <select
                id="report-semester"
                aria-label="Học kỳ"
                value={selectedSemesterPublicId}
                onChange={(event) => handleSemesterChange(event.target.value)}
                disabled={isLoadingSemesters || termsOfYear.length === 0}
                className={selectClass}
              >
                {termsOfYear.map((item) => (
                  <option key={item.publicId} value={item.publicId}>
                    {item.term?.trim() || item.name}
                  </option>
                ))}
              </select>
              <ChevronDown size={16} className={selectChevronClass} />
            </div>
          </div>

          {/* Hạn nộp báo cáo (1 ô ngang hàng với 2 ô lọc, giống Hạn đăng ký) */}
          <div
            id="reportDeadlineText"
            className="min-h-10 rounded-lg border border-slate-200 bg-white px-3.5 py-2 flex flex-wrap items-center gap-2 text-[13px] min-w-0"
          >
            <Clock size={15} className="shrink-0 text-slate-500" />
            <span className="font-semibold text-slate-500 whitespace-nowrap">
              {formatReportDeadlineName(
                reportData?.deadlineName,
                'Hạn nộp báo cáo',
              )}
              :
            </span>
            {isPending ? (
              <Skeleton className="h-4 w-44" />
            ) : isError ? (
              <span className="font-medium text-rose-600">
                Không tải được thời hạn nộp.
              </span>
            ) : (
              <>
                <span className="font-bold text-slate-800 leading-snug">
                  {deadlineBox.rangeText}
                </span>
                <span className="hidden sm:inline-block h-4 w-px bg-slate-200" />
                <span
                  className={cn(
                    'inline-flex w-fit items-center px-2 py-0.5 rounded-full text-[11px] font-semibold whitespace-nowrap',
                    deadlineBox.badgeClassName,
                  )}
                >
                  {deadlineBox.countdownLabel}
                </span>
              </>
            )}
          </div>
        </div>

        {/* Tầng 2: Thông tin đề tài, GVHD & nút NỘP / NỘP LẠI */}
        <div className="px-5 py-4">
          {isPending ? (
            <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1fr)_auto] gap-4 items-center">
              <div className="space-y-2">
                <Skeleton className="h-4 w-48" />
                <Skeleton className="h-5 w-80 max-w-full" />
                <Skeleton className="h-4 w-56" />
              </div>
              <Skeleton className="h-9 w-36 rounded-lg" />
            </div>
          ) : isError ? (
            <div
              role="alert"
              className="rounded-lg bg-rose-50 border border-rose-200 p-3 text-xs font-medium text-rose-700"
            >
              Không tải được thông tin báo cáo Final từ máy chủ. Vui lòng thử lại sau.
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1fr)_auto] divide-y lg:divide-y-0 lg:divide-x divide-slate-100 items-center gap-4 lg:gap-0">
              {/* Cột 1: Thông tin đề tài & GVHD */}
              <div className="lg:pr-5 space-y-1.5">
                <div className="flex items-center gap-1.5">
                  <BookOpenCheck className="w-4 h-4 text-[#1565C0] shrink-0" />
                  <h2 className="text-xs font-bold text-slate-800">Thông tin đề tài</h2>
                </div>

                {isDisqualified ? (
                  <div
                    role="alert"
                    className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800 space-y-1"
                  >
                    <p className="font-bold flex items-center gap-1.5">
                      <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0" />
                      <span>Đề tài đã bị đình chỉ (DISQUALIFIED)</span>
                    </p>
                    <p className="text-[11px] text-rose-700">
                      Lý do: {reportData?.disqualificationReason || 'Không xác định'}
                    </p>
                  </div>
                ) : !hasTopic ? (
                  <p className="text-xs text-slate-600">
                    Bạn chưa nằm trong danh sách sinh viên thực hiện đồ án của học kỳ này.
                  </p>
                ) : (
                  <>
                    <p className="text-xs sm:text-[13px] font-bold text-slate-900 leading-snug wrap-break-word">
                      {reportData?.topicName || 'Chưa có tên đề tài'}
                    </p>
                    <div className="text-xs text-slate-600 space-y-0.5">
                      <div>
                        Giáo viên hướng dẫn:{' '}
                        <strong className="text-slate-800 font-semibold">
                          {reportData?.lecturerName || 'Chưa phân công'}
                        </strong>
                      </div>
                      {reportData?.coLecturerName && (
                        <div>
                          Đồng GVHD:{' '}
                          <strong className="text-slate-800 font-medium">
                            {reportData.coLecturerName}
                          </strong>
                        </div>
                      )}
                    </div>
                  </>
                )}

                {!isCurrentSemester ? (
                  <p className="text-[11.5px] font-medium rounded-md px-2.5 py-1.5 border leading-snug bg-slate-50 text-slate-600 border-slate-200 w-fit">
                    Chỉ có thể nộp báo cáo trong học kỳ hiện tại.
                  </p>
                ) : (
                  !isDisqualified &&
                  !isOutlinePending &&
                  !submitState.canSubmit &&
                  submitState.reason && (
                    <p
                      className={cn(
                        'text-[11.5px] font-medium rounded-md px-2.5 py-1.5 border leading-snug w-fit',
                        reportData?.status === 'APPROVED'
                          ? 'bg-emerald-50 text-emerald-800 border-emerald-200'
                          : 'bg-amber-50 text-amber-800 border-amber-200',
                      )}
                    >
                      {submitState.reason}
                    </p>
                  )
                )}
              </div>

              {/* Cột 2: Nút NỘP / NỘP LẠI */}
              <div className="pt-4 lg:pt-0 lg:pl-5 flex items-center justify-start lg:justify-center">
                <button
                  type="button"
                  id="btnOpenSubmitReportModal"
                  disabled={!canSubmit || submitReportMutation.isPending}
                  onClick={() => setSubmitModalOpen(true)}
                  className="h-9 px-5 rounded-lg border border-[#1565C0] text-[#1565C0] hover:bg-blue-50/70 disabled:border-slate-200 disabled:text-slate-400 disabled:bg-slate-100 disabled:cursor-not-allowed text-xs font-bold transition flex items-center gap-1.5 cursor-pointer shadow-xs whitespace-nowrap uppercase tracking-wide"
                >
                  <Upload className="w-4 h-4" />
                  <span id="submitBtnLabel">
                    {submitReportMutation.isPending
                      ? 'Đang nộp...'
                      : hasSubmittedBefore
                        ? 'NỘP LẠI'
                        : 'NỘP BÁO CÁO'}
                  </span>
                </button>
              </div>
            </div>
          )}
        </div>
      </div>

      {/* 2. Khối Phiếu theo dõi tiến độ (chỉ hiển thị tên phiếu GVHD tải lên) */}
      {(isPending || (!isError && hasTopic)) && (
        <div className="rounded-xl border border-slate-200/90 bg-white px-5 py-4 shadow-xs flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
          <div className="flex items-center gap-2 shrink-0">
            <ClipboardCheck className="w-4 h-4 text-[#1565C0]" />
            <h2 className="text-xs sm:text-[13px] font-bold text-slate-900">
              Phiếu theo dõi tiến độ
            </h2>
          </div>

          {isPending ? (
            <Skeleton className="h-4 w-56" />
          ) : !progressReport?.progressFile ? (
            <p className="text-xs text-slate-500">
              Giảng viên hướng dẫn chưa tải lên phiếu theo dõi tiến độ.
            </p>
          ) : (
            <div className="text-xs">
              {renderFileLink(
                progressReport.progressFile,
                'Phieu_theo_doi_tien_do',
                'Xem phiếu theo dõi tiến độ',
                trackingDisplayFileName,
              )}
            </div>
          )}
        </div>
      )}

      {/* 3. KHỐI LỊCH SỬ NỘP BÁO CÁO */}
      <div className="bg-white rounded-xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="px-5 py-3.5 border-b border-slate-100 flex items-center gap-2">
          <Clock className="w-4 h-4 text-[#1565C0]" />
          <h2
            className="text-xs sm:text-[13px] font-bold text-slate-900"
            id="historyTableTitle"
          >
            Lịch sử nộp báo cáo
          </h2>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs sm:text-[13px] text-slate-600 border-collapse">
            <thead className="bg-slate-50/70 text-[12px] font-bold text-slate-700 border-b border-slate-100">
              <tr>
                <th className="py-3 px-5 font-semibold text-slate-700">
                  Thời gian nộp
                </th>
                <th className="py-3 px-5 font-semibold text-slate-700">
                  Tên tệp
                </th>
                <th className="py-3 px-5 font-semibold text-slate-700">
                  Trạng thái
                </th>
                <th className="py-3 px-5 font-semibold text-slate-700">
                  Kết quả kiểm tra trùng
                </th>
                <th className="py-3 px-5 font-semibold text-slate-700">
                  Nhận xét của GVHD
                </th>
              </tr>
            </thead>
            <tbody
              id="reportHistoryTableBody"
              className="divide-y divide-slate-100 bg-white"
            >
              {isPending ? (
                Array.from({ length: 2 }).map((_, idx) => (
                  <tr key={idx}>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-28" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-44" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-5 w-28 rounded-full" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-36" /></td>
                    <td className="py-3.5 px-5"><Skeleton className="h-4 w-48" /></td>
                  </tr>
                ))
              ) : isError ? (
                <tr>
                  <td colSpan={5} className="py-8 px-5 text-center text-rose-600 text-xs font-medium">
                    Không tải được lịch sử nộp báo cáo từ máy chủ. Vui lòng thử lại sau.
                  </td>
                </tr>
              ) : histories.length === 0 ? (
                <tr>
                  <td
                    colSpan={5}
                    className="py-10 text-center text-slate-400 text-xs"
                  >
                    <FileX size={32} className="text-slate-300 mx-auto mb-2" />
                    Chưa có lần nộp báo cáo Final nào trong học kỳ này.
                  </td>
                </tr>
              ) : (
                histories.map((row) => (
                  <tr
                    key={row.publicId}
                    className="hover:bg-slate-50/70 transition border-b border-slate-100"
                  >
                    <td className="py-3.5 px-5 text-slate-900 font-medium whitespace-nowrap">
                      {formatDate(row.submittedAt, 'full') || '—'}
                    </td>

                    <td className="py-3.5 px-5">
                      {renderFileLink(
                        row.finalHistoryFile,
                        'Bao_cao_Final',
                        'Xem tệp báo cáo',
                        reportDisplayFileName,
                      )}
                    </td>

                    <td className="py-3.5 px-5 whitespace-nowrap">
                      {renderStatusBadge(row.status, row.statusDescription, row.reviewedAt)}
                    </td>

                    <td className="py-3.5 px-5">
                      <div className="flex flex-col items-start gap-1">
                        <span className="font-semibold text-slate-800 text-xs">
                          {row.plagiarismRate !== null
                            ? `Tỷ lệ trùng lặp: ${row.plagiarismRate}%`
                            : 'Chưa chấm'}
                        </span>
                        {row.plagiarismHistoryFile &&
                          renderFileLink(
                            row.plagiarismHistoryFile,
                            'Ket_qua_kiem_tra_trung',
                            'Xem file minh chứng kiểm tra trùng lặp',
                            plagiarismDisplayFileName,
                          )}
                      </div>
                    </td>

                    <td className="py-3.5 px-5 text-xs text-slate-700 leading-relaxed max-w-[280px] wrap-break-word">
                      {row.supervisorFeedback || '—'}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Submit Report Modal */}
      <SubmitReportModal
        open={submitModalOpen}
        isSubmitting={submitReportMutation.isPending}
        isResubmit={hasSubmittedBefore}
        onClose={() => setSubmitModalOpen(false)}
        onSubmitReport={handleSubmitReport}
      />
    </div>
  )
}
