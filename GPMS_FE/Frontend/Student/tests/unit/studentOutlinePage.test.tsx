import { describe, expect, it, vi, beforeEach } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import StudentOutlinePage from '@/features/outline_management/pages/StudentOutlinePage'

const mockGetMyTopicOverview = vi.fn()
const mockGetMyOutline = vi.fn()
const mockGetCurrentSemester = vi.fn()
const mockGetAllSemesters = vi.fn()

vi.mock('@/features/auth', () => ({
  useMyInfo: () => ({ data: { name: 'Nguyễn Văn An', roles: ['STUDENT'] } }),
}))

vi.mock('@/features/registration_management', () => ({
  useCurrentSemester: () => ({ data: mockGetCurrentSemester() }),
  useSemesters: () => ({ data: mockGetAllSemesters(), isLoading: false }),
}))

vi.mock('@/features/outline_management/hooks/useTopicTitle', () => ({
  TOPIC_TITLE_KEYS: { all: ['topic-title'] },
  useMyTopicOverview: (semesterId?: string) => ({
    data: mockGetMyTopicOverview(semesterId),
    isPending: false,
    isError: false,
  }),
  useConfirmInitialTitle: () => ({ mutate: vi.fn(), isPending: false }),
  useRequestChangeTitle: () => ({ mutate: vi.fn(), isPending: false }),
}))

vi.mock('@/features/outline_management/hooks/useOutlineManagement', () => ({
  STUDENT_OUTLINE_KEYS: { all: ['student-outline'] },
  useMyOutline: (semesterId?: string) => ({
    data: mockGetMyOutline(semesterId),
    isPending: false,
    isError: false,
  }),
  useSubmitOutline: () => ({ mutate: vi.fn(), isPending: false }),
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
      <StudentOutlinePage />
    </QueryClientProvider>,
  )
}

describe('StudentOutlinePage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockGetCurrentSemester.mockReturnValue(SEMESTERS[0])
    mockGetAllSemesters.mockReturnValue(SEMESTERS)
    mockGetMyTopicOverview.mockReturnValue({
      topicPublicId: 'top-1',
      officialName: 'Đề tài mẫu',
      provisionalName: null,
      currentStage: 'STAGE_2_TOPIC_CONFIRMED',
      currentStageDescription: 'Đã chốt tên đề tài',
      status: 'IN_PROGRESS',
      disqualificationReason: null,
      lecturerPublicId: 'lec-1',
      lecturerName: 'TS. Trần Văn Bình',
      coLecturerPublicId: null,
      coLecturerName: null,
      deadlineName: 'Hạn nộp đề cương',
      deadlineStartDate: '2026-11-01T00:00:00',
      deadlineEndDate: '2026-11-29T16:13:00',
      deadlineActive: true,
      deadlineStatus: 'OPEN',
      histories: [],
    })
    mockGetMyOutline.mockReturnValue({
      publicId: 'out-1',
      topicPublicId: 'top-1',
      topicName: 'Đề tài mẫu',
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
      reviewerPublicId: null,
      reviewerName: null,
      title: 'Đề tài mẫu',
      outlineFile: null,
      status: null,
      statusDescription: null,
      reviewFeedback: null,
      advisorFeedback: null,
      submittedAt: null,
      reviewedAt: null,
      canReview: false,
      canWriteAdvisorFeedback: false,
      deadlineName: 'Hạn nộp đề cương',
      deadlineStartDate: '2026-11-01T00:00:00',
      deadlineEndDate: '2026-11-29T16:13:00',
      deadlineActive: true,
      deadlineStatus: 'OPEN',
      histories: [],
    })
  })

  it('hiển thị 2 ô lọc Năm học / Học kỳ không có tiêu đề ngoài và ô Hạn nộp đề cương giống Hạn đăng ký', async () => {
    const user = userEvent.setup()
    renderPage()

    const yearSelect = screen.getByRole('combobox', { name: 'Năm học' })
    const semSelect = screen.getByRole('combobox', { name: 'Học kỳ' })
    expect(yearSelect).toHaveValue('2026-2027')
    expect(semSelect).toHaveValue('sem-1')
    expect(screen.queryByText('Năm học')).not.toBeInTheDocument()
    expect(screen.queryByText('Học kỳ')).not.toBeInTheDocument()

    const deadlineBox = document.getElementById('outlineDeadlineText')
    expect(deadlineBox).toBeInTheDocument()
    expect(deadlineBox).toHaveTextContent('Hạn nộp đề cương:')
    expect(deadlineBox).toHaveTextContent(/Còn .*phút|Đã hết hạn/)

    expect(mockGetMyTopicOverview).toHaveBeenCalledWith('sem-1')
    expect(mockGetMyOutline).toHaveBeenCalledWith('sem-1')

    await user.selectOptions(yearSelect, '2025-2026')
    expect(semSelect).toHaveValue('sem-2')
    expect(mockGetMyTopicOverview).toHaveBeenCalledWith('sem-2')
    expect(mockGetMyOutline).toHaveBeenCalledWith('sem-2')
    expect(
      screen.getByText('Chỉ có thể chốt tên hoặc nộp đề cương trong học kỳ hiện tại.'),
    ).toBeInTheDocument()
  })

  it('hiển thị tên tệp đề cương là tên sinh viên không dấu, bỏ icon mắt và mở URL gốc ở tab mới', () => {
    mockGetMyOutline.mockReturnValue({
      publicId: 'out-1',
      topicPublicId: 'top-1',
      topicName: 'Đề tài mẫu',
      currentStage: 'STAGE_2_TOPIC_CONFIRMED',
      topicStatus: 'IN_PROGRESS',
      disqualificationReason: null,
      studentPublicId: 'stu-1',
      studentCode: '2051060001',
      studentName: 'Phạm Thái An',
      lecturerPublicId: 'lec-1',
      lecturerName: 'TS. Trần Văn Bình',
      coLecturerPublicId: null,
      coLecturerName: null,
      reviewerPublicId: null,
      reviewerName: null,
      title: 'Đề tài mẫu',
      outlineFile: 'https://res.cloudinary.com/demo/raw/upload/de_cuong_bat_ky.pdf',
      status: 'PENDING',
      statusDescription: 'Đang chờ duyệt',
      reviewFeedback: null,
      advisorFeedback: null,
      submittedAt: '2026-11-12T10:00:00',
      reviewedAt: null,
      canReview: false,
      canWriteAdvisorFeedback: false,
      deadlineName: 'Hạn nộp đề cương',
      deadlineStartDate: '2026-11-01T00:00:00',
      deadlineEndDate: '2026-11-29T16:13:00',
      deadlineActive: true,
      deadlineStatus: 'OPEN',
      histories: [
        {
          publicId: 'hist-1',
          outlineHistoryFile: 'https://res.cloudinary.com/demo/raw/upload/de_cuong_bat_ky.pdf',
          submissionNote: null,
          status: 'PENDING',
          statusDescription: 'Đang chờ duyệt',
          submittedAt: '2026-11-12T10:00:00',
          reviewerPublicId: null,
          reviewerName: null,
          reviewFeedback: null,
          advisorFeedback: null,
          reviewedAt: null,
        },
      ],
    })

    const { container } = renderPage()

    const fileLink = screen.getByRole('link', { name: 'Pham_Thai_An_Decuong' })
    expect(fileLink).toHaveAttribute(
      'href',
      'https://res.cloudinary.com/demo/raw/upload/de_cuong_bat_ky.pdf',
    )
    expect(fileLink).toHaveAttribute('target', '_blank')
    expect(fileLink).toHaveAttribute('rel', 'noopener noreferrer')
    expect(container.querySelectorAll('a')).toHaveLength(1)
  })
})
