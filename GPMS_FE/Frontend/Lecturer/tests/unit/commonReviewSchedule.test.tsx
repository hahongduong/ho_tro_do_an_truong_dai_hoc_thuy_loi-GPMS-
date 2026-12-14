import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CommonReviewScheduleDialog } from '@/features/lecturer/defense_management/components/CommonReviewScheduleDialog'
import { ReviewScheduleGroups } from '@/features/lecturer/defense_management/components/ReviewScheduleGroups'
import { groupReviewSchedules } from '@/features/lecturer/defense_management/utils/reviewScheduleGroups'
import type { MyExaminerAssignment } from '@/features/lecturer/defense_management/types'

const mutate = vi.fn()
vi.mock('@/features/lecturer/defense_management/hooks/useExaminerReview', () => ({
  useScheduleExaminerReviewBatch: () => ({ mutate, isPending: false }),
}))

const student = (id: string, studentName: string, extra: Partial<MyExaminerAssignment> = {}) =>
  ({
    examinerAssignmentPublicId: id,
    studentName,
    studentCode: `SV-${id}`,
    scheduleOpen: true,
    editable: true,
    scheduleStartAt: null,
    scheduleEndAt: null,
    reviewDate: null,
    reviewStartTime: null,
    reviewEndTime: null,
    reviewLocation: null,
    ...extra,
  }) as MyExaminerAssignment

const slot = (location: string): Partial<MyExaminerAssignment> => ({
  reviewDate: '2026-12-05',
  reviewStartTime: '08:00',
  reviewEndTime: '09:00',
  reviewLocation: location,
})

const students = [
  student('a', 'Nguyễn Văn An', slot('Phòng 302')),
  student('b', 'Trần Thị Bình', slot(' phòng 302 ')),
  student('c', 'Trần Hoàng Lâm'),
  student('d', 'Lê Bảo Châu', { editable: false }),
]

beforeEach(() => mutate.mockReset())

describe('groupReviewSchedules', () => {
  it('gom cùng ngày, giờ, địa điểm (không phân biệt hoa thường) và tách sinh viên chưa có lịch', () => {
    const { groups, unscheduled } = groupReviewSchedules(students)

    expect(groups).toHaveLength(1)
    expect(groups[0].students.map((s) => s.examinerAssignmentPublicId)).toEqual(['a', 'b'])
    expect(unscheduled.map((s) => s.examinerAssignmentPublicId)).toEqual(['c', 'd'])
  })

  it('khác địa điểm thì là lịch khác', () => {
    const { groups } = groupReviewSchedules([students[0], student('e', 'Phạm Gia Bảo', slot('Phòng 303'))])

    expect(groups).toHaveLength(2)
  })
})

describe('ReviewScheduleGroups', () => {
  it('thẻ lịch chung thu gọn, mở ra thấy sinh viên; không còn xếp / đổi lịch riêng', async () => {
    const user = userEvent.setup()
    const onOpenCommonSchedule = vi.fn()
    render(<ReviewScheduleGroups assignments={students} onOpenCommonSchedule={onOpenCommonSchedule} />)
    expect(screen.queryByText('Nguyễn Văn An')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /08:00–09:00/ }))

    expect(screen.getByText('Nguyễn Văn An')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Đổi lịch' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Xếp lịch' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Xếp lịch chung/ }))
    expect(onOpenCommonSchedule).toHaveBeenCalledTimes(1)
  })
})

describe('CommonReviewScheduleDialog', () => {
  const fill = async (user: ReturnType<typeof userEvent.setup>, container: HTMLElement) => {
    await user.type(container.querySelector('input[type="date"]') as HTMLInputElement, '2026-12-05')
    await user.click(screen.getByRole('button', { name: '09:00 – 09:45' }))
    await user.type(screen.getByPlaceholderText(/Phòng 301-A2/), 'Phòng 401')
  }

  it('chọn sẵn sinh viên sửa được, khóa sinh viên không sửa được và báo số lịch bị ghi đè', () => {
    render(<CommonReviewScheduleDialog councilPublicId="c1" assignments={students} onClose={vi.fn()} />)

    const boxes = screen.getAllByRole('checkbox')
    expect(boxes.map((box) => (box as HTMLInputElement).checked)).toEqual([true, true, true, false])
    expect(boxes[3]).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Xếp lịch cho 3 SV (ghi đè 2 lịch cũ)' })).toBeInTheDocument()
  })

  it('gửi đúng các sinh viên được chọn cùng một lịch', async () => {
    const user = userEvent.setup()
    render(<CommonReviewScheduleDialog councilPublicId="c1" assignments={students} onClose={vi.fn()} />)
    await fill(user, document.body)
    await user.click(screen.getAllByRole('checkbox')[1])

    await user.click(screen.getByRole('button', { name: /Xếp lịch cho 2 SV/ }))

    await waitFor(() => expect(mutate).toHaveBeenCalledTimes(1))
    expect(mutate.mock.calls[0][0]).toEqual({
      examinerAssignmentPublicIds: ['a', 'c'],
      reviewDate: '2026-12-05',
      reviewStartTime: '09:00',
      reviewEndTime: '09:45',
      reviewLocation: 'Phòng 401',
      reviewNote: null,
    })
  })

  it('không chọn sinh viên nào thì không gửi', async () => {
    const user = userEvent.setup()
    render(<CommonReviewScheduleDialog councilPublicId="c1" assignments={[students[2]]} onClose={vi.fn()} />)
    await fill(user, document.body)
    await user.click(screen.getByRole('checkbox'))

    await user.click(screen.getByRole('button', { name: /Xếp lịch cho 0 SV/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Vui lòng chọn ít nhất 1 sinh viên')
    expect(mutate).not.toHaveBeenCalled()
  })
})
