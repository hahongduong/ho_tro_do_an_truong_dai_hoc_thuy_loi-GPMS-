import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { RubricGradingPanel } from '@/features/lecturer/defense_management/components/RubricGradingPanel'
import { decisionByScore, weightedTotal } from '@/features/lecturer/defense_management/utils/reviewEligibility'
import type { MyExaminerAssignment } from '@/features/lecturer/defense_management/types'

const mocks = vi.hoisted(() => ({ evaluation: {} as Record<string, unknown>, mutate: vi.fn() }))

vi.mock('@/features/auth', () => ({ useMyInfo: () => ({ data: { name: 'Nguyễn KTPM' } }) }))
vi.mock('@/features/lecturer/defense_management/hooks/useExaminerReview', () => ({
  useExaminerEvaluation: () => ({ data: mocks.evaluation, isPending: false, isError: false }),
  useSaveExaminerEvaluation: () => ({ mutate: mocks.mutate, isPending: false }),
}))
vi.mock('@/features/lecturer/defense_management/components/RubricSheetExportActions', () => ({
  RubricSheetExportActions: () => null,
}))

const evaluation = (extra: Record<string, unknown> = {}) => ({
  examinerAssignmentPublicId: 'a',
  editable: true,
  gradingOpen: true,
  defenseEditing: false,
  decision: 'PENDING',
  question1: 'Câu hỏi 1',
  question2: 'Câu hỏi 2',
  sheet: {
    status: null,
    generalComment: 'Nhận xét',
    updatedAt: null,
    groups: [
      {
        groupPublicId: 'g',
        name: 'Chất lượng',
        criteria: [
          { criteriaPublicId: 'c1', name: 'Nội dung', weight: 50, score: null },
          { criteriaPublicId: 'c2', name: 'Trình bày', weight: 50, score: null },
        ],
      },
    ],
  },
  ...extra,
})

const renderPanel = () =>
  render(
    <RubricGradingPanel
      assignment={
        { examinerAssignmentPublicId: 'a', examinerOrder: 1, studentName: 'An' } as MyExaminerAssignment
      }
    />,
  )

const selected = () => {
  const group = screen.getByRole('group', { name: 'Điều kiện bảo vệ' })
  return group.querySelector('[aria-current="true"]')?.textContent ?? null
}

beforeEach(() => {
  mocks.mutate.mockReset()
  mocks.evaluation = evaluation()
})

describe('weightedTotal / decisionByScore', () => {
  const half = (a: number, b: number) => weightedTotal([{ score: a, weight: 50 }, { score: b, weight: 50 }])

  it('làm tròn HALF_UP giống BE ở sát mốc đạt', () => {
    expect(half(5.4, 5.5)).toBe(5.5) // 5.45
    expect(half(5.4, 5.4)).toBe(5.4)
    expect(weightedTotal([{ score: 5.4, weight: 60 }, { score: 5.5, weight: 40 }])).toBe(5.4) // 5.44
  })

  it('từ 5.5 là đủ điều kiện', () => {
    expect(decisionByScore(5.4)).toBe('REJECTED')
    expect(decisionByScore(5.5)).toBe('APPROVED')
    expect(decisionByScore(5.6)).toBe('APPROVED')
  })
})

describe('RubricGradingPanel - điều kiện bảo vệ', () => {
  it('chỉ hiển thị, tự đổi theo điểm đang nhập, chưa chấm đủ thì không chọn ô nào', async () => {
    const user = userEvent.setup()
    renderPanel()
    const group = screen.getByRole('group', { name: 'Điều kiện bảo vệ' })
    expect(within(group).queryAllByRole('button')).toHaveLength(0)

    const [first, second] = screen.getAllByPlaceholderText('0')
    await user.type(first, '5.4')
    expect(selected()).toBeNull()

    await user.type(second, '5.4')
    expect(selected()).toBe('Không đủ điều kiện bảo vệ')

    await user.clear(second)
    await user.type(second, '5.5')
    expect(selected()).toBe('Đủ điều kiện bảo vệ')
  })

  it('nộp phiếu không gửi quyết định lên BE', async () => {
    const user = userEvent.setup()
    renderPanel()
    const [first, second] = screen.getAllByPlaceholderText('0')
    await user.type(first, '8')
    await user.type(second, '7')

    await user.click(screen.getByRole('button', { name: 'Nộp phiếu chính thức' }))
    // Bấm nộp chỉ mở hộp xác nhận, chưa gửi request
    expect(mocks.mutate).not.toHaveBeenCalled()
    await user.click(screen.getByRole('button', { name: 'Xác nhận nộp phiếu' }))

    expect(mocks.mutate).toHaveBeenCalledTimes(1)
    expect(mocks.mutate.mock.calls[0][0]).not.toHaveProperty('decision')
  })

  it('bấm Xem lại trong hộp xác nhận thì không nộp phiếu', async () => {
    const user = userEvent.setup()
    renderPanel()
    const [first, second] = screen.getAllByPlaceholderText('0')
    await user.type(first, '8')
    await user.type(second, '7')

    await user.click(screen.getByRole('button', { name: 'Nộp phiếu chính thức' }))
    expect(screen.getByText('Xác nhận nộp phiếu phản biện')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Xem lại' }))

    expect(mocks.mutate).not.toHaveBeenCalled()
  })

  it('V6: trong buổi bảo vệ, điểm dưới 5.5 bị chặn kèm lý do; từ 5.5 thì lưu được', async () => {
    mocks.evaluation = evaluation({ defenseEditing: true, decision: 'APPROVED' })
    const user = userEvent.setup()
    renderPanel()
    const [first, second] = screen.getAllByPlaceholderText('0')
    await user.type(first, '5')
    await user.type(second, '5')

    expect(screen.getByText(/không thể lưu điểm 5\.0/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Nộp phiếu chính thức' }))
    expect(mocks.mutate).not.toHaveBeenCalled()
    expect(screen.queryByText('Xác nhận nộp phiếu phản biện')).not.toBeInTheDocument()

    await user.clear(first)
    await user.type(first, '6')
    await user.clear(second)
    await user.type(second, '5')
    expect(screen.queryByText(/không thể lưu điểm/)).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Nộp phiếu chính thức' }))
    await user.click(screen.getByRole('button', { name: 'Xác nhận nộp phiếu' }))
    expect(mocks.mutate).toHaveBeenCalledTimes(1)
  })

  it('phiếu khóa hoặc đang trong buổi bảo vệ thì hiện quyết định đã lưu', () => {
    mocks.evaluation = evaluation({ defenseEditing: true, decision: 'APPROVED' })
    renderPanel()

    expect(selected()).toBe('Đủ điều kiện bảo vệ')
    expect(screen.getByText('Trong buổi bảo vệ, quyết định phản biện được giữ nguyên.')).toBeInTheDocument()
  })
})
