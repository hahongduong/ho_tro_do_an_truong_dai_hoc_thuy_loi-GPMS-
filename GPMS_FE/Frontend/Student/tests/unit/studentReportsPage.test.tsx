import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import StudentReportsPage from '@/features/reports_management/pages/StudentReportsPage'

const mockGetMyFinalReport = vi.fn()
const mockGetCurrentSemester = vi.fn()
const mockGetAllSemesters = vi.fn()

vi.mock('@/features/registration_management', () => ({
  useCurrentSemester: () => ({ data: mockGetCurrentSemester() }),
  useSemesters: () => ({ data: mockGetAllSemesters(), isLoading: false }),
}))

vi.mock('@/features/reports_management/components/DefenseRevisionSection', () => ({
  DefenseRevisionSection: () => null,
}))

vi.mock('@/features/reports_management/hooks/useReportsManagement', () => ({
  STUDENT_REPORT_KEYS: { all: ['student-report'] },
  useMyFinalReport: (semesterId?: string) => ({
    data: mockGetMyFinalReport(semesterId),
    isPending: false,
    isError: false,
  }),
  useSubmitFinalReport: () => ({ mutateAsync: vi.fn(), isPending: false }),
}))

const SEMESTERS = [
  {
    id: '1',
    publicId: 'sem-1',
    name: 'Học kỳ 1 năm học 2026-2027',
    academicYear: '2026-2027',
    term: 'HK1',
    startDate: '2026-09-01',
    endDate: '2027-01-15',
    status: 'Đang diễn ra',
    statusCode: 'ONGOING',
  },
  {
    id: '2',
    publicId: 'sem-2',
    name: 'Học kỳ 2 năm học 2025-2026',
    academicYear: '2025-2026',
    term: 'HK2',
    startDate: '2026-01-20',
    endDate: '2026-06-30',
    status: 'Đã kết thúc',
    statusCode: 'COMPLETED',
  },
]

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })
  return render(
    <QueryClientProvider client={queryClient}>
      <StudentReportsPage />
    </QueryClientProvider>,
  )
}

describe('StudentReportsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockGetCurrentSemester.mockReturnValue(SEMESTERS[0])
    mockGetAllSemesters.mockReturnValue(SEMESTERS)
    mockGetMyFinalReport.mockReturnValue({
      publicId: 'rep-1',
      topicPublicId: 'top-1',
      topicName: 'Hệ thống Quản lý Đồ án TLU',
      currentStage: 'STAGE_3_OUTLINE_APPROVED',
      topicStatus: 'IN_PROGRESS',
      disqualificationReason: null,
      studentPublicId: 'stu-1',
      studentCode: '2051060001',
      studentName: 'Nguyễn Văn An',
      lecturerPublicId: 'lec-1',
      lecturerName: 'TS. Trần Văn Bình',
      coLecturerPublicId: null,
      coLecturerName: null,
      finalReportFile: 'https://res.cloudinary.com/demo/raw/upload/Bao_cao_v1.pdf',
      plagiarismRate: null,
      plagiarismFile: null,
      supervisorFeedback: null,
      status: 'PENDING',
      statusDescription: 'Đã nộp, chờ nhận xét',
      submittedAt: '2026-11-12T15:30:00',
      reviewedAt: null,
      progressReport: {
        publicId: 'prog-1',
        progressFile: 'https://res.cloudinary.com/demo/raw/upload/Phieu_theo_doi_2051060001.pdf',
        supervisorNote: 'Sinh viên làm đúng tiến độ.',
        submittedAt: '2026-11-10T09:00:00',
        supervisorPublicId: 'lec-1',
        supervisorName: 'TS. Trần Văn Bình',
      },
      canSubmitProgressReport: false,
      canReview: false,
      deadlineName: 'Hạn nộp báo cáo',
      deadlineStartDate: '2026-11-01T00:00:00',
      deadlineEndDate: '2026-11-29T16:30:00',
      deadlineActive: true,
      deadlineStatus: 'OPEN',
      histories: [],
    })
  })

  it('hiển thị 2 ô lọc Năm học / Học kỳ, ô Hạn nộp báo cáo giống Hạn đăng ký, bỏ Báo cáo Final hiện tại và rút gọn Phiếu theo dõi', async () => {
    const user = userEvent.setup()
    renderPage()

    const yearSelect = screen.getByRole('combobox', { name: 'Năm học' })
    const semSelect = screen.getByRole('combobox', { name: 'Học kỳ' })
    expect(yearSelect).toHaveValue('2026-2027')
    expect(semSelect).toHaveValue('sem-1')
    expect(screen.queryByText('Năm học')).not.toBeInTheDocument()
    expect(screen.queryByText('Học kỳ')).not.toBeInTheDocument()

    const deadlineBox = document.getElementById('reportDeadlineText')
    expect(deadlineBox).toBeInTheDocument()
    expect(deadlineBox).toHaveTextContent('Hạn nộp báo cáo:')
    expect(deadlineBox).toHaveTextContent(/Còn .*phút|Đã hết hạn/)

    // Khối Báo cáo Final hiện tại đã bị xóa
    expect(screen.queryByText('Báo cáo Final hiện tại')).not.toBeInTheDocument()

    // Khối Phiếu theo dõi chỉ hiển thị tên phiếu mà giảng viên đẩy lên
    expect(screen.getByText('Phiếu theo dõi tiến độ')).toBeInTheDocument()
    expect(screen.getByText('Phieu_theo_doi_2051060001.pdf')).toBeInTheDocument()
    expect(screen.queryByText('Giảng viên tải lên:')).not.toBeInTheDocument()
    expect(screen.queryByText('Thời gian cập nhật:')).not.toBeInTheDocument()
    expect(screen.queryByText('Ghi chú của GVHD:')).not.toBeInTheDocument()
    expect(screen.queryByText('Sinh viên làm đúng tiến độ.')).not.toBeInTheDocument()

    expect(mockGetMyFinalReport).toHaveBeenCalledWith('sem-1')

    await user.selectOptions(yearSelect, '2025-2026')
    expect(semSelect).toHaveValue('sem-2')
    expect(mockGetMyFinalReport).toHaveBeenCalledWith('sem-2')
    expect(
      screen.getByText('Chỉ có thể nộp báo cáo trong học kỳ hiện tại.'),
    ).toBeInTheDocument()
  })

  it('giữ nguyên cảnh báo đỏ DISQUALIFIED và không lặp lại dòng cảnh báo vàng bên dưới', () => {
    mockGetMyFinalReport.mockReturnValue({
      publicId: null,
      topicPublicId: 'top-1',
      topicName: 'Hệ thống Quản lý Đồ án TLU',
      currentStage: 'STAGE_2_TOPIC_CONFIRMED',
      topicStatus: 'DISQUALIFIED',
      disqualificationReason: 'Không hoàn thành phê duyệt đề cương đúng hạn',
      studentPublicId: 'stu-1',
      studentCode: '2051060001',
      studentName: 'Nguyễn Văn An',
      lecturerPublicId: 'lec-1',
      lecturerName: 'TS. Trần Văn Bình',
      coLecturerPublicId: null,
      coLecturerName: null,
      finalReportFile: null,
      plagiarismRate: null,
      plagiarismFile: null,
      supervisorFeedback: null,
      status: null,
      statusDescription: null,
      submittedAt: null,
      reviewedAt: null,
      progressReport: null,
      canSubmitProgressReport: false,
      canReview: false,
      deadlineName: 'Hạn nộp báo cáo',
      deadlineStartDate: null,
      deadlineEndDate: null,
      deadlineActive: null,
      deadlineStatus: 'NOT_CONFIGURED',
      histories: [],
    })

    renderPage()

    expect(screen.getByText('Đề tài đã bị đình chỉ (DISQUALIFIED)')).toBeInTheDocument()
    expect(
      screen.getByText('Lý do: Không hoàn thành phê duyệt đề cương đúng hạn'),
    ).toBeInTheDocument()
    expect(
      screen.queryByText(/không thể nộp báo cáo Final\./),
    ).not.toBeInTheDocument()
  })

  it('hiển thị tên tệp báo cáo SV nộp theo tên không dấu, giữ nguyên file của GVHD, bỏ icon mắt và mở tab mới', () => {
    mockGetMyFinalReport.mockReturnValue({
      publicId: 'rep-1',
      topicPublicId: 'top-1',
      topicName: 'Hệ thống Quản lý Đồ án TLU',
      currentStage: 'STAGE_3_OUTLINE_APPROVED',
      topicStatus: 'IN_PROGRESS',
      disqualificationReason: null,
      studentPublicId: 'stu-1',
      studentCode: '2051060001',
      studentName: 'Phạm Thái An',
      lecturerPublicId: 'lec-1',
      lecturerName: 'TS. Trần Văn Bình',
      coLecturerPublicId: null,
      coLecturerName: null,
      finalReportFile: 'https://res.cloudinary.com/demo/raw/upload/bao_cao_bat_ky.pdf',
      plagiarismRate: 12,
      plagiarismFile: 'https://res.cloudinary.com/demo/raw/upload/minh_chung_dao_van.pdf',
      supervisorFeedback: 'Đạt yêu cầu',
      status: 'APPROVED',
      statusDescription: 'Đã duyệt đạt',
      submittedAt: '2026-11-12T15:30:00',
      reviewedAt: '2026-11-13T10:00:00',
      progressReport: {
        publicId: 'prog-1',
        topicPublicId: 'top-1',
        progressFile: 'https://res.cloudinary.com/demo/raw/upload/Phieu_theo_doi_2051060001.pdf',
        supervisorNote: null,
        submittedAt: '2026-11-10T09:00:00',
        supervisorPublicId: 'lec-1',
        supervisorName: 'TS. Trần Văn Bình',
      },
      canSubmitProgressReport: false,
      canReview: false,
      deadlineName: 'Hạn nộp báo cáo',
      deadlineStartDate: '2026-11-01T00:00:00',
      deadlineEndDate: '2026-11-29T16:30:00',
      deadlineActive: true,
      deadlineStatus: 'OPEN',
      histories: [
        {
          publicId: 'hist-1',
          finalHistoryFile: 'https://res.cloudinary.com/demo/raw/upload/bao_cao_bat_ky.pdf',
          plagiarismRate: 12,
          plagiarismHistoryFile: 'https://res.cloudinary.com/demo/raw/upload/minh_chung_dao_van.pdf',
          status: 'APPROVED',
          statusDescription: 'Đã duyệt đạt',
          supervisorFeedback: 'Đạt yêu cầu',
          submittedAt: '2026-11-12T15:30:00',
          reviewedAt: '2026-11-13T10:00:00',
        },
      ],
    })

    const { container } = renderPage()

    const reportLink = screen.getByRole('link', { name: 'Pham Thai An' })
    expect(reportLink).toHaveAttribute(
      'href',
      'https://res.cloudinary.com/demo/raw/upload/bao_cao_bat_ky.pdf',
    )
    expect(reportLink).toHaveAttribute('target', '_blank')

    const progressLink = screen.getByRole('link', { name: 'Phieu_theo_doi_2051060001.pdf' })
    expect(progressLink).toHaveAttribute('target', '_blank')

    const plagiarismLink = screen.getByRole('link', { name: 'minh_chung_dao_van.pdf' })
    expect(plagiarismLink).toHaveAttribute('target', '_blank')

    // Chỉ có 3 link (phiếu theo dõi, báo cáo SV nộp, minh chứng trùng lặp) — không còn link icon mắt
    expect(container.querySelectorAll('a')).toHaveLength(3)
  })

  it('không hiển thị thông báo chưa hoàn thành phê duyệt đề cương khi đề tài chưa duyệt đề cương', () => {
    mockGetMyFinalReport.mockReturnValue({
      publicId: null,
      topicPublicId: 'top-1',
      topicName: 'Hệ thống Quản lý Đồ án TLU',
      currentStage: 'STAGE_2_TOPIC_CONFIRMED',
      topicStatus: 'IN_PROGRESS',
      disqualificationReason: null,
      studentPublicId: 'stu-1',
      studentCode: '2051060001',
      studentName: 'Nguyễn Văn An',
      lecturerPublicId: 'lec-1',
      lecturerName: 'TS. Trần Văn Bình',
      coLecturerPublicId: null,
      coLecturerName: null,
      finalReportFile: null,
      plagiarismRate: null,
      plagiarismFile: null,
      supervisorFeedback: null,
      status: null,
      statusDescription: null,
      submittedAt: null,
      reviewedAt: null,
      progressReport: null,
      canSubmitProgressReport: false,
      canReview: false,
      deadlineName: 'Hạn nộp báo cáo',
      deadlineStartDate: '2026-11-01T00:00:00',
      deadlineEndDate: '2026-11-29T16:30:00',
      deadlineActive: true,
      deadlineStatus: 'OPEN',
      histories: [],
    })

    renderPage()

    expect(
      screen.queryByText('Đề tài chưa hoàn thành phê duyệt đề cương, chưa thể nộp báo cáo Final.'),
    ).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /NỘP BÁO CÁO/i })).toBeDisabled()
  })
})
