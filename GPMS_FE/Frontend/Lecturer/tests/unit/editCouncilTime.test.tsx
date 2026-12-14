import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/types'
import { CouncilTable } from '@/features/department/council_management/components/CouncilTable'
import { EditCouncilTimeDialog } from '@/features/department/council_management/components/EditCouncilTimeDialog'
import type { DefenseCouncil } from '@/features/department/council_management/types'

const api = vi.hoisted(() => ({ updateTime: vi.fn(), updateLocation: vi.fn() }))
vi.mock('@/features/department/council_management/services/defenseCouncilApi', () => ({
  defenseCouncilApi: api,
}))

const council = (extra: Partial<DefenseCouncil> = {}): DefenseCouncil => ({
  publicId: 'c1',
  code: 'KTPM202601',
  name: 'HD KTPM 01',
  location: 'P.301',
  defenseStartTime: '2026-12-10T08:00:00',
  defenseEndTime: '2026-12-12T17:00:00',
  status: 'DRAFT',
  studentCount: 0,
  memberCount: 0,
  members: [],
  ...extra,
})

const wrap = (ui: React.ReactNode) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      {ui}
    </QueryClientProvider>,
  )

beforeEach(() => {
  api.updateTime.mockReset()
})

describe('Sửa ngày giờ bảo vệ của 1 hội đồng', () => {
  it('nút ở cột Thao tác: hiện khi được sửa, ẩn với hội đồng đã kết thúc hoặc khi mốc không mở', async () => {
    const onEditTime = vi.fn()
    const { rerender } = wrap(
      <CouncilTable
        councils={[council(), council({ publicId: 'c2', name: 'HD KTPM 02', status: 'COMPLETED' })]}
        onViewDetail={() => {}}
        onCreate={() => {}}
        onEditTime={onEditTime}
      />,
    )

    await userEvent.click(screen.getByRole('button', { name: 'Sửa ngày giờ bảo vệ HD KTPM 01' }))
    expect(onEditTime).toHaveBeenCalledWith(expect.objectContaining({ publicId: 'c1' }))
    expect(screen.queryByRole('button', { name: 'Sửa ngày giờ bảo vệ HD KTPM 02' })).not.toBeInTheDocument()

    rerender(
      <QueryClientProvider client={new QueryClient()}>
        <CouncilTable councils={[council()]} onViewDetail={() => {}} onCreate={() => {}} onEditTime={onEditTime} canEdit={false} />
      </QueryClientProvider>,
    )
    expect(screen.queryByRole('button', { name: /Sửa ngày giờ bảo vệ/ })).not.toBeInTheDocument()
  })

  it('điền sẵn ngày giờ hiện tại và gửi ngày giờ mới', async () => {
    api.updateTime.mockResolvedValue(council())
    const onOpenChange = vi.fn()
    wrap(<EditCouncilTimeDialog council={council()} onOpenChange={onOpenChange} />)

    expect(screen.getByLabelText('Từ ngày')).toHaveValue('2026-12-10')
    expect(screen.getByLabelText('Giờ bắt đầu')).toHaveValue('08:00')
    expect(screen.getByLabelText('Giờ kết thúc')).toHaveValue('17:00')

    fireEvent.change(screen.getByLabelText('Từ ngày'), { target: { value: '2026-12-11' } })
    fireEvent.change(screen.getByLabelText('Giờ bắt đầu'), { target: { value: '07:30' } })
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))

    await waitFor(() =>
      expect(api.updateTime).toHaveBeenCalledWith('c1', {
        defenseStartTime: '2026-12-11T07:30',
        defenseEndTime: '2026-12-12T17:00',
      }),
    )
    await waitFor(() => expect(onOpenChange).toHaveBeenCalledWith(false))
  })

  it('kết thúc trước bắt đầu thì báo dưới ô, không gọi API', async () => {
    wrap(<EditCouncilTimeDialog council={council()} onOpenChange={() => {}} />)

    fireEvent.change(screen.getByLabelText('Đến ngày'), { target: { value: '2026-12-09' } })
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText('Thời gian kết thúc phải sau thời gian bắt đầu')).toBeInTheDocument()
    expect(api.updateTime).not.toHaveBeenCalled()
  })

  it('ngoài mốc tổ chức bảo vệ: hiện nguyên lỗi của BE trong hộp, không đóng hộp', async () => {
    const message =
      'Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN: 00:00 01/12/2026 - 23:59 20/12/2026'
    api.updateTime.mockRejectedValue(new ApiError(message, 3214, 400))
    const onOpenChange = vi.fn()
    wrap(<EditCouncilTimeDialog council={council()} onOpenChange={onOpenChange} />)

    fireEvent.change(screen.getByLabelText('Đến ngày'), { target: { value: '2026-12-25' } })
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(message)
    expect(onOpenChange).not.toHaveBeenCalled()
  })
})
