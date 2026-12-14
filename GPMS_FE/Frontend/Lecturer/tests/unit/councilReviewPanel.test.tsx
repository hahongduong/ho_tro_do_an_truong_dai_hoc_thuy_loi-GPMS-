import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CouncilReviewPanel } from '@/features/lecturer/defense_management/components/CouncilReviewPanel'
import ReviewRedirectPage from '@/features/lecturer/defense_management/pages/ReviewRedirectPage'
import type { MyExaminerAssignment } from '@/features/lecturer/defense_management/types'

const hooks = vi.hoisted(() => ({
  useMyExaminerAssignments: vi.fn(),
  useMyCouncilExaminerAssignments: vi.fn(),
  useScheduleExaminerReviewBatch: vi.fn(),
}))

vi.mock('@/features/lecturer/defense_management/hooks/useExaminerReview', () => hooks)
vi.mock('@/features/lecturer/defense_management/components/RubricGradingPanel', () => ({
  RubricGradingPanel: ({ assignment }: { assignment: MyExaminerAssignment }) => (
    <div>Đang chấm {assignment.studentName}</div>
  ),
}))

const assignment = (id: string, councilPublicId: string, studentName: string) =>
  ({
    examinerAssignmentPublicId: id,
    examinerOrder: 1,
    councilPublicId,
    councilCode: councilPublicId,
    councilName: councilPublicId,
    studentCode: `SV-${id}`,
    studentName,
    topicName: null,
    sheetStatus: null,
    sheetScore: null,
    reviewDate: null,
    reviewStartTime: null,
    scheduleOpen: false,
    editable: false,
    gradingStartAt: null,
    gradingCloseAt: null,
  }) as unknown as MyExaminerAssignment

const renderPanel = (councilPublicId: string, initialAssignmentId?: string) =>
  render(
    <MemoryRouter>
      <CouncilReviewPanel
        councilPublicId={councilPublicId}
        timeDisplay="Chưa sắp lịch"
        location={null}
        initialAssignmentId={initialAssignmentId}
      />
    </MemoryRouter>,
  )

const all = [
  assignment('a', 'c1', 'Nguyễn Văn An'),
  assignment('b', 'c1', 'Trần Thị Bình'),
  assignment('x', 'c2', 'Lê Bảo Châu'),
]

beforeEach(() => {
  hooks.useMyExaminerAssignments.mockReturnValue({ data: all, isPending: false, isError: false })
  // Giống BE: chỉ trả suất của Hội đồng được hỏi
  hooks.useMyCouncilExaminerAssignments.mockReset().mockImplementation((councilPublicId: string) => ({
    data: all.filter((a) => a.councilPublicId === councilPublicId),
    isPending: false,
    isError: false,
  }))
})

describe('CouncilReviewPanel', () => {
  it('chỉ tải và hiện sinh viên của Hội đồng đang mở', () => {
    renderPanel('c1')

    expect(hooks.useMyCouncilExaminerAssignments).toHaveBeenCalledWith('c1')
    expect(hooks.useMyExaminerAssignments).not.toHaveBeenCalled()

    expect(screen.getByText('Trần Thị Bình')).toBeInTheDocument()
    expect(screen.queryByText('Lê Bảo Châu')).not.toBeInTheDocument()
  })

  it('hiện thông tin Hội đồng, thiếu thì ghi Chưa cập nhật', () => {
    renderPanel('c1')

    // Mã — tên Hội đồng đã hiện ở ô chọn Hội đồng trên thanh đầu trang, không lặp lại trong tab
    expect(screen.queryByText('HD01 — Hội đồng 1')).not.toBeInTheDocument()
    expect(screen.getAllByText('Chưa cập nhật')).toHaveLength(2)
  })

  it('chọn sẵn sinh viên theo suất phản biện truyền vào', () => {
    renderPanel('c1', 'b')

    expect(screen.getByText('Đang chấm Trần Thị Bình')).toBeInTheDocument()
  })

  it('báo trống khi không phản biện sinh viên nào của Hội đồng', () => {
    renderPanel('c3')

    expect(
      screen.getByText('Bạn không được phân công phản biện sinh viên nào trong Hội đồng này.'),
    ).toBeInTheDocument()
  })
})

describe('ReviewRedirectPage', () => {
  const LocationProbe = () => {
    const location = useLocation()
    return <div>{location.pathname + location.search}</div>
  }

  const renderRedirect = (id: string) =>
    render(
      <MemoryRouter initialEntries={[`/lecturer/defense/reviews/${id}`]}>
        <Routes>
          <Route
            path="/lecturer/defense/reviews/:examinerAssignmentPublicId"
            element={<ReviewRedirectPage />}
          />
          <Route path="*" element={<LocationProbe />} />
        </Routes>
      </MemoryRouter>,
    )

  it('link cũ mở tab Phản biện của đúng Hội đồng', () => {
    renderRedirect('x')

    expect(screen.getByText('/lecturer/defense/councils/c2?tab=review&sv=x')).toBeInTheDocument()
  })

  it('không tìm thấy suất phản biện thì về danh sách Hội đồng', () => {
    renderRedirect('missing')

    expect(screen.getByText('/lecturer/defense/councils')).toBeInTheDocument()
  })
})
