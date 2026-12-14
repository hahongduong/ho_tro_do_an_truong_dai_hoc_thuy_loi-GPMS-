import React from 'react'
import { ChevronDown, Clock } from 'lucide-react'
import type {
  AdvisorRegistrationDeadlineStatus,
  AdvisorRegistrationResponse,
} from '../types/registration.types'
import type { Semester } from '../types/semester.types'

interface RegistrationOverviewCardProps {
  mentor: string
  coMentor?: string
  topic: string
  deadlineText: string
  countdownLabel: string
  deadlineStatus: AdvisorRegistrationDeadlineStatus | null
  currentRegistration: AdvisorRegistrationResponse | null
  hasAssignedMentor: boolean
  isAssignmentLocked?: boolean
  isLatestRejected: boolean
  isCurrentSemester: boolean
  isDeadlineOpen: boolean
  academicYears: string[]
  selectedAcademicYear: string
  termsOfYear: Semester[]
  selectedSemesterPublicId: string
  onAcademicYearChange: (academicYear: string) => void
  onSemesterChange: (semesterPublicId: string) => void
  onPrimaryAction: () => void
}

// Ẩn mũi tên mặc định của trình duyệt (appearance-none) để tự đặt icon, chừa chỗ bên phải bằng pr-10
const selectClass =
  'h-10 w-full appearance-none rounded-lg border border-slate-200 bg-white pl-3 pr-10 text-[13px] font-bold text-slate-800 outline-none transition focus:border-blue-400 focus:ring-2 focus:ring-blue-100 disabled:cursor-not-allowed disabled:bg-slate-100 cursor-pointer'

const selectChevronClass =
  'pointer-events-none absolute right-4 top-1/2 -translate-y-1/2 text-slate-500'

function getCountdownBadgeClass(
  deadlineStatus: AdvisorRegistrationDeadlineStatus | null,
): string {
  switch (deadlineStatus) {
    case 'OPEN':
      return 'bg-blue-50 text-[#1565C0]'
    case 'NOT_STARTED':
      return 'bg-amber-50 text-amber-700'
    case 'CLOSED':
      return 'bg-rose-50 text-rose-700'
    case 'INACTIVE':
    case 'NOT_CONFIGURED':
    default:
      return 'bg-slate-100 text-slate-600'
  }
}

export const RegistrationOverviewCard: React.FC<
  RegistrationOverviewCardProps
> = ({
  mentor,
  coMentor = '',
  topic,
  deadlineText,
  countdownLabel,
  deadlineStatus,
  currentRegistration,
  hasAssignedMentor,
  isAssignmentLocked = false,
  isLatestRejected,
  isCurrentSemester,
  isDeadlineOpen,
  academicYears,
  selectedAcademicYear,
  termsOfYear,
  selectedSemesterPublicId,
  onAcademicYearChange,
  onSemesterChange,
  onPrimaryAction,
}) => {
  let buttonText = 'Tạo đơn đăng ký GVHD'
  let buttonTitle = 'Tạo đơn đăng ký GVHD'
  let disabledReason: string | null = null
  let isDisabled = false

  const activeButtonClass =
    'inline-flex items-center justify-center px-4 h-10 rounded-lg bg-[#1565C0] text-white text-[13px] font-semibold hover:bg-[#0D47A1] shadow-xs cursor-pointer transition-colors whitespace-nowrap'
  const disabledButtonClass =
    'inline-flex items-center justify-center px-4 h-10 rounded-lg bg-slate-200 text-slate-500 text-[13px] font-semibold cursor-not-allowed shadow-none border border-slate-300 whitespace-nowrap'

  // 1. Sinh viên đã có GVHD chính thức (TBM đã chốt danh sách hoặc đã có GVHD chính thức)
  if (hasAssignedMentor) {
    isDisabled = true
    buttonText = 'Đã có GVHD'
    disabledReason = 'Đã được phân công GVHD chính thức'
    buttonTitle = 'Sinh viên đã được phân công giảng viên hướng dẫn.'
  }
  // 2. Đơn đã được duyệt hoặc chỉ định nhưng TBM chưa chốt danh sách
  else if (
    !isAssignmentLocked &&
    (currentRegistration?.status === 'HOD_APPROVED' ||
      currentRegistration?.status === 'ASSIGNED_BY_HOD')
  ) {
    isDisabled = true
    buttonText = 'Đang chờ TBM chốt danh sách'
    disabledReason = 'Đơn đã được duyệt, chờ Trưởng bộ môn chốt danh sách'
    buttonTitle = 'Đơn đăng ký đang chờ Trưởng bộ môn chốt danh sách.'
  }
  // 3. Đơn mới nhất đã được GVHD duyệt, chờ TBM thẩm định
  else if (currentRegistration?.status === 'TEACHER_APPROVED') {
    isDisabled = true
    buttonText = 'Đang chờ TBM chốt danh sách'
    disabledReason = 'GVHD đã duyệt, chờ Trưởng bộ môn thẩm định'
    buttonTitle = 'Đơn đăng ký đang chờ Trưởng bộ môn chốt danh sách.'
  }
  // 3. Các trạng thái có thể thao tác (PENDING, REJECTED, hoặc chưa có đơn)
  else {
    if (currentRegistration?.status === 'PENDING') {
      buttonText = 'Chỉnh sửa đơn đăng ký'
      buttonTitle = 'Nhấp để chỉnh sửa đơn đăng ký đang chờ duyệt'
    } else if (
      currentRegistration?.status === 'REJECTED' ||
      isLatestRejected
    ) {
      buttonText = 'Tạo đơn đăng ký mới'
      buttonTitle =
        'Đơn đăng ký trước đó đã bị từ chối. Nhấp để gửi đơn mới.'
    }

    if (!isCurrentSemester) {
      isDisabled = true
      disabledReason = 'Chỉ thao tác trong học kỳ hiện tại'
      buttonTitle =
        'Chỉ có thể tạo hoặc chỉnh sửa đơn đăng ký trong học kỳ hiện tại.'
    } else if (!isDeadlineOpen) {
      isDisabled = true
      switch (deadlineStatus) {
        case 'CLOSED':
          disabledReason = 'Đã hết thời hạn đăng ký GVHD'
          buttonTitle = 'Đã hết thời hạn đăng ký giảng viên hướng dẫn.'
          break
        case 'NOT_STARTED':
          disabledReason = 'Chưa tới thời gian mở đăng ký'
          buttonTitle = 'Chưa tới thời gian mở đợt đăng ký giảng viên hướng dẫn.'
          break
        case 'INACTIVE':
          disabledReason = 'Đợt đăng ký chưa kích hoạt'
          buttonTitle = 'Mốc thời hạn đăng ký chưa được kích hoạt đầy đủ.'
          break
        case 'NOT_CONFIGURED':
        default:
          disabledReason = 'Chưa thiết lập hạn đăng ký'
          buttonTitle = 'Nhà trường chưa thiết lập thời hạn đăng ký GVHD cho học kỳ này.'
          break
      }
    }
  }

  return (
    <div className="w-full rounded-xl border border-slate-200/90 bg-white shadow-xs">
      {/* Tầng 1: bộ lọc năm học / học kỳ + ô hạn đăng ký */}
      <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-3 px-4 sm:px-5 py-3.5 border-b border-slate-100">
        <div className="flex flex-wrap items-center gap-3">
          {/* Lọc theo năm học */}
          <div className="relative w-40">
            <select
              id="registration-academic-year"
              aria-label="Năm học"
              value={selectedAcademicYear}
              onChange={(event) => onAcademicYearChange(event.target.value)}
              disabled={academicYears.length === 0}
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
              id="registration-semester"
              aria-label="Học kỳ"
              value={selectedSemesterPublicId}
              onChange={(event) => onSemesterChange(event.target.value)}
              disabled={termsOfYear.length === 0}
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

        {/* Hạn đăng ký (1 ô ngang hàng với 2 ô lọc) */}
        <div className="min-h-10 rounded-lg border border-slate-200 bg-white px-3.5 py-2 flex flex-wrap items-center gap-2 text-[13px] min-w-0">
          <Clock size={15} className="shrink-0 text-slate-500" />
          <span className="font-semibold text-slate-500 whitespace-nowrap">
            Hạn đăng ký:
          </span>
          <span className="font-bold text-slate-800 leading-snug">
            {deadlineText || 'Chưa thiết lập'}
          </span>
          <span className="hidden sm:inline-block h-4 w-px bg-slate-200" />
          <span
            className={`inline-flex w-fit items-center px-2 py-0.5 rounded-full text-[11px] font-semibold whitespace-nowrap ${getCountdownBadgeClass(
              deadlineStatus,
            )}`}
          >
            {countdownLabel}
          </span>
        </div>
      </div>

      {/* Tầng 2: thông tin đăng ký — hiển thị đầy đủ, chữ dài tự xuống dòng */}
      <div className="grid grid-cols-1 md:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_minmax(0,1.5fr)_auto] divide-y md:divide-y-0 md:divide-x divide-slate-100">
        {/* Giảng viên hướng dẫn 1 (chính) */}
        <div className="px-4 sm:px-5 py-4 min-w-0">
          <div className="text-xs font-semibold text-slate-500 mb-1.5">
            Giảng viên hướng dẫn 1
          </div>
          <p className="text-[14px] font-bold text-slate-900 leading-snug break-words">
            {(mentor ?? '').trim() || 'Chưa có'}
          </p>
        </div>

        {/* Giảng viên hướng dẫn 2 (phụ) */}
        <div className="px-4 sm:px-5 py-4 min-w-0">
          <div className="text-xs font-semibold text-slate-500 mb-1.5">
            Giảng viên hướng dẫn 2
          </div>
          <p className="text-[14px] font-bold text-slate-900 leading-snug break-words">
            {(coMentor ?? '').trim() || '-'}
          </p>
        </div>

        {/* Tên đề tài chính thức */}
        <div className="px-4 sm:px-5 py-4 min-w-0">
          <div className="text-xs font-semibold text-slate-500 mb-1.5">
            Đề tài đăng ký
          </div>
          <p className="text-[14px] font-bold text-slate-900 leading-snug break-words">
            {topic || 'Chưa có'}
          </p>
        </div>

        {/* Nút đăng ký */}
        <div className="px-4 sm:px-5 py-4 flex flex-col items-start md:items-end justify-center gap-1">
          <button
            type="button"
            disabled={isDisabled}
            title={buttonTitle}
            onClick={onPrimaryAction}
            className={isDisabled ? disabledButtonClass : activeButtonClass}
          >
            <span>{buttonText}</span>
          </button>

          {isDisabled && disabledReason && (
            <span className="text-[11px] text-slate-500 md:text-right">
              {disabledReason}
            </span>
          )}
        </div>
      </div>
    </div>
  )
}
