import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CouncilReviewPanel } from '@/features/lecturer/defense_management/components/CouncilReviewPanel'
import type { MyExaminerAssignment } from '@/features/lecturer/defense_management/types'

const mocks = vi.hoisted(() => ({ mutate: vi.fn() }))

const sheet = {
  status: null,
  generalComment: '',
  updatedAt: null,
  groups: [
    {
      groupPublicId: 'g',
      name: 'Chất lượng',
      criteria: [{ criteriaPublicId: 'c1', name: 'Nội dung', weight: 100, score: null }],
    },
  ],
}

const student = (id: string, studentName: string) =>
  ({
    examinerAssignmentPublicId: id,
    examinerOrder: 1,
    councilPublicId: 'c1',
    councilCode: 'HD01',
    studentCode: `SV-${id}`,
    studentName,
    topicName: null,
    sheetStatus: null,
    sheetScore: null,
    reviewDate: null,
    reviewStartTime: null,
    scheduleOpen: false,
    editable: false,
    coExaminer: null,
  }) as unknown as MyExaminerAssignment

const assignments = [student('a', 'Nguyễn Văn An'), student('b', 'Trần Thị Bình')]

vi.mock('@/features/auth', () => ({ useMyInfo: () => ({ data: { name: 'GV' } }) }))
vi.mock('@/features/lecturer/defense_management/components/RubricSheetExportActions', () => ({
  RubricSheetExportActions: () => null,
}))
vi.mock('@/features/lecturer/defense_management/hooks/useExaminerReview', () => ({
  useMyCouncilExaminerAssignments: () => ({ data: assignments, isPending: false, isError: false }),
  useScheduleExaminerReviewBatch: vi.fn(),
  useExaminerEvaluation: (id: string) => ({
    data: {
      examinerAssignmentPublicId: id,
      editable: true,
      gradingOpen: true,
      defenseEditing: false,
      decision: 'PENDING',
      question1: null,
      question2: null,
      sheet,
    },
    isPending: false,
  }),
  useSaveExaminerEvaluation: () => ({ mutate: mocks.mutate, isPending: false }),
}))

const renderPanel = () =>
  render(
    <MemoryRouter initialEntries={['/review']}>
      <Link to="/other">Menu khác</Link>
      <Routes>
        <Route
          path="/review"
          element={
            <CouncilReviewPanel
              councilPublicId="c1"
              timeDisplay="Chưa sắp lịch"
              location={null}
            />
          }
        />
        <Route path="/other" element={<div>Trang khác</div>} />
      </Routes>
    </MemoryRouter>,
  )

const score = () => screen.getByPlaceholderText('0')
const showingStudent = () => screen.getByText('Họ và tên sinh viên:').parentElement?.textContent
const dialogTitle = () => screen.queryByText('Phiếu chấm chưa lưu')

beforeEach(() => {
  mocks.mutate.mockReset()
})

describe('CouncilReviewPanel - không mất điểm đang nhập (V2)', () => {
  it('chưa bấm chọn ai, tìm kiếm người khác vẫn giữ phiếu và điểm đang nhập', async () => {
    const user = userEvent.setup()
    renderPanel()
    await user.type(score(), '8')

    await user.type(screen.getByPlaceholderText('Tìm tên SV, MSSV, đề tài...'), 'Bình')

    expect(showingStudent()).toContain('Nguyễn Văn An')
    expect(score()).toHaveValue(8)
  })

  it('đổi sinh viên khi chưa lưu thì hỏi; Ở lại giữ nguyên, Bỏ thay đổi mới chuyển', async () => {
    const user = userEvent.setup()
    renderPanel()
    await user.type(score(), '8')

    await user.click(screen.getByText('Trần Thị Bình'))
    expect(dialogTitle()).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Ở lại' }))
    expect(showingStudent()).toContain('Nguyễn Văn An')
    expect(score()).toHaveValue(8)

    await user.click(screen.getByText('Trần Thị Bình'))
    await user.click(screen.getByRole('button', { name: 'Bỏ thay đổi' }))
    expect(showingStudent()).toContain('Trần Thị Bình')
    expect(score()).toHaveValue(null)
  })

  it('chưa sửa gì thì đổi sinh viên ngay, không hỏi', async () => {
    const user = userEvent.setup()
    renderPanel()

    await user.click(screen.getByText('Trần Thị Bình'))

    expect(dialogTitle()).not.toBeInTheDocument()
    expect(showingStudent()).toContain('Trần Thị Bình')
  })

  it('bấm menu khác và đổi tab con đều bị hỏi trước', async () => {
    const user = userEvent.setup()
    renderPanel()
    await user.type(score(), '8')

    await user.click(screen.getByRole('button', { name: /Bảng danh sách/ }))
    await user.click(screen.getByRole('button', { name: 'Ở lại' }))
    await user.click(screen.getByRole('link', { name: 'Menu khác' }))
    expect(screen.queryByText('Trang khác')).not.toBeInTheDocument()
    expect(dialogTitle()).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Bỏ thay đổi' }))
    expect(screen.getByText('Trang khác')).toBeInTheDocument()
  })

  it('lưu thành công rồi thì không hỏi nữa', async () => {
    mocks.mutate.mockImplementation((_payload, options) => options.onSuccess?.())
    const user = userEvent.setup()
    renderPanel()
    await user.type(score(), '8')
    await user.click(screen.getByRole('button', { name: 'Lưu nháp' }))

    await user.click(screen.getByRole('link', { name: 'Menu khác' }))

    expect(screen.getByText('Trang khác')).toBeInTheDocument()
  })
})
