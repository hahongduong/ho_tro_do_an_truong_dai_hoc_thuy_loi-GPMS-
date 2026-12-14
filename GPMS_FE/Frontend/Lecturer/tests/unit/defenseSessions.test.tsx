import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/types'
import { DefenseScheduleBoard } from '@/features/lecturer/defense_management/components/DefenseScheduleBoard'
import {
  buildSessionDrafts,
  councilWindowError,
  distributeEvenly,
  validateSessionDrafts,
} from '@/features/lecturer/defense_management/utils/defenseSessions'
import type { DefenseSlot } from '@/features/lecturer/defense_management/types'

const api = vi.hoisted(() => ({
  getCouncilDefenseSchedule: vi.fn(),
  scheduleDefenseSlot: vi.fn(),
  autoCreateSessions: vi.fn(),
  updateDefenseSession: vi.fn(),
  deleteDefenseSession: vi.fn(),
}))
vi.mock('@/features/lecturer/defense_management/services/defenseSchedule.service', () => ({
  defenseScheduleService: api,
}))

const student = (id: string, studentName: string, extra: Partial<DefenseSlot> = {}) =>
  ({
    defenseAssignmentPublicId: id,
    studentCode: `SV-${id}`,
    studentName,
    topicName: null,
    supervisorName: null,
    slotOrder: null,
    defenseStartTime: null,
    defenseEndTime: null,
    room: null,
    sessionPublicId: null,
    defenseStatus: extra.defenseStartTime ? 'SCHEDULED' : 'READY_FOR_DEFENSE',
    canSchedule: true,
    canUnschedule: false,
    canAutoAssign: extra.canSchedule !== false && !extra.defenseStartTime,
    ...extra,
  }) as DefenseSlot

const inFirstSession = (slotOrder: number): Partial<DefenseSlot> => ({
  slotOrder,
  sessionPublicId: 's1',
  defenseStartTime: '2026-12-10T08:00:00',
  defenseEndTime: '2026-12-10T10:00:00',
  room: '401',
  canUnschedule: true,
})

const schedule = (students: DefenseSlot[]) => ({
  councilPublicId: 'c1',
  code: 'HD01',
  location: '401',
  defenseStartTime: '2026-12-10T08:00:00',
  defenseEndTime: '2026-12-10T17:00:00',
  deadlineStartAt: null,
  deadlineEndAt: null,
  canSchedule: true,
  scheduleBlockedReason: null,
  sessions: [
    { sessionPublicId: 's1', name: 'Ca A', sessionDate: '2026-12-10', startTime: '08:00', endTime: '10:00' },
    { sessionPublicId: 's2', name: 'Ca B', sessionDate: '2026-12-10', startTime: '10:00', endTime: '12:00' },
  ],
  students,
})

const renderBoard = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <DefenseScheduleBoard councilPublicId="c1" />
    </QueryClientProvider>,
  )

beforeEach(() => {
  api.getCouncilDefenseSchedule
    .mockReset()
    .mockResolvedValue(
      schedule([student('new', 'Trần Thị Bình'), student('a', 'Nguyễn Văn An', inFirstSession(1))]),
    )
  api.scheduleDefenseSlot.mockReset().mockResolvedValue(undefined)
  api.autoCreateSessions.mockReset().mockResolvedValue('Đã tạo ca')
  api.updateDefenseSession.mockReset().mockResolvedValue(undefined)
})

describe('chia sinh viên vào ca', () => {
  it('chia đều theo thứ tự, chênh nhau tối đa 1', () => {
    const groups = distributeEvenly([1, 2, 3, 4, 5, 6, 7, 8, 9, 10], 3)

    expect(groups.map((g) => g.length)).toEqual([4, 3, 3])
    expect(groups.flat()).toEqual([1, 2, 3, 4, 5, 6, 7, 8, 9, 10])
    expect(distributeEvenly([1], 3).map((g) => g.length)).toEqual([1, 0, 0])
  })

  const times = (drafts: ReturnType<typeof buildSessionDrafts>) =>
    drafts.map((d) => [d.name, d.sessionDate, d.startTime, d.endTime])

  it('gợi ý lần lượt 07:00 rồi 13:00, hết ngày sang ngày kế tiếp, không bỏ cuối tuần', () => {
    // 11/12/2026 là Thứ Sáu
    const drafts = buildSessionDrafts(5, '2026-12-11T07:00:00', '2026-12-20T17:00:00', '', [])

    expect(times(drafts)).toEqual([
      ['Ca 1', '2026-12-11', '07:00', '11:00'],
      ['Ca 2', '2026-12-11', '13:00', '17:00'],
      ['Ca 3', '2026-12-12', '07:00', '11:00'],
      ['Ca 4', '2026-12-12', '13:00', '17:00'],
      ['Ca 5', '2026-12-13', '07:00', '11:00'],
    ])
    expect(validateSessionDrafts(drafts, [])).toEqual(['', '', '', '', ''])
  })

  it('bỏ qua buổi đã có ca và tên đã dùng, qua được cuối tháng', () => {
    const existing = [{ name: 'Ca 1', sessionDate: '2026-12-31', startTime: '08:00', endTime: '10:00' }]

    const drafts = buildSessionDrafts(2, '2026-12-31T07:00:00', '2027-01-05T17:00:00', '', existing)

    expect(times(drafts)).toEqual([
      ['Ca 2', '2026-12-31', '13:00', '17:00'],
      ['Ca 3', '2027-01-01', '07:00', '11:00'],
    ])
  })

  it('co ca cho vừa khung Hội đồng; vượt khung thì báo lỗi trên form', () => {
    const window = ['2026-12-10T08:00:00', '2026-12-10T16:00:00'] as const

    const drafts = buildSessionDrafts(3, ...window, '', [])

    expect(times(drafts)).toEqual([
      ['Ca 1', '2026-12-10', '08:00', '11:00'],
      ['Ca 2', '2026-12-10', '13:00', '16:00'],
      ['Ca 3', '2026-12-11', '07:00', '11:00'],
    ])
    expect(drafts.map((d) => councilWindowError(d, ...window))).toEqual([
      '',
      '',
      expect.stringContaining('Ngoài khung giờ của Hội đồng'),
    ])
  })

  it('Hội đồng bắt đầu buổi chiều thì bỏ buổi sáng đầu tiên', () => {
    const drafts = buildSessionDrafts(2, '2026-12-10T13:00:00', '2026-12-12T17:00:00', '', [])

    expect(times(drafts)).toEqual([
      ['Ca 1', '2026-12-10', '13:00', '17:00'],
      ['Ca 2', '2026-12-11', '07:00', '11:00'],
    ])
  })

  it('báo ca chồng giờ, cho phép nối tiếp', () => {
    const existing = [{ name: 'Ca A', sessionDate: '2026-12-10', startTime: '08:00', endTime: '10:00' }]
    const draft = (name: string, startTime: string) => ({
      name,
      sessionDate: '2026-12-10',
      startTime,
      endTime: '12:00',
    })

    expect(validateSessionDrafts([draft('Ca 1', '10:00')], existing)).toEqual([''])
    expect(validateSessionDrafts([draft('Ca 1', '09:00')], existing)[0]).toContain('Chồng giờ với "Ca A"')
    expect(validateSessionDrafts([draft('ca a', '10:00')], existing)).toEqual(['Tên ca đã tồn tại'])
  })
})

describe('DefenseScheduleBoard', () => {
  it('ca mặc định thu gọn, tiêu đề chỉ có ngày, giờ bắt đầu, số SV; mở ra mới thấy sinh viên', async () => {
    const user = userEvent.setup()
    renderBoard()

    const header = await screen.findByRole('button', { name: /^Ca A/ })
    expect(header).toHaveAttribute('aria-expanded', 'false')
    expect(header).toHaveTextContent('Bắt đầu 08h00 · 1 SV')
    expect(header).not.toHaveTextContent('10h00')
    expect(screen.queryByRole('combobox', { name: 'Chuyển ca - Nguyễn Văn An' })).not.toBeInTheDocument()

    await user.click(header)

    expect(screen.getByRole('combobox', { name: 'Chuyển ca - Nguyễn Văn An' })).toBeInTheDocument()
  })

  it('chuyển ca chỉ gửi ca đích, giữ số thứ tự, không gửi giờ', async () => {
    const user = userEvent.setup()
    renderBoard()
    await user.click(await screen.findByRole('button', { name: /^Ca A/ }))

    await user.selectOptions(screen.getByRole('combobox', { name: 'Chuyển ca - Nguyễn Văn An' }), 's2')

    await waitFor(() => expect(api.scheduleDefenseSlot).toHaveBeenCalledTimes(1))
    expect(api.scheduleDefenseSlot.mock.calls[0].slice(0, 2)).toEqual([
      'a',
      { slotOrder: 1, room: '401', sessionPublicId: 's2' },
    ])
  })

  it('sinh viên chưa có ca được "Xếp vào ca" với số thứ tự chưa dùng', async () => {
    const user = userEvent.setup()
    renderBoard()

    await user.selectOptions(await screen.findByRole('combobox', { name: 'Xếp vào ca - Trần Thị Bình' }), 's2')

    await waitFor(() => expect(api.scheduleDefenseSlot).toHaveBeenCalledTimes(1))
    expect(api.scheduleDefenseSlot.mock.calls[0].slice(0, 2)).toEqual([
      'new',
      { slotOrder: 2, room: '401', sessionPublicId: 's2' },
    ])
  })

  it('không còn chọn thủ công: không ô tích, không "Gán vào", không kéo thả', async () => {
    const user = userEvent.setup()
    const { container } = renderBoard()
    await user.click(await screen.findByRole('button', { name: /^Ca A/ }))

    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Gán vào|Chọn 10 SV|chia tự động/ })).not.toBeInTheDocument()
    expect(container.querySelector('[draggable="true"]')).toBeNull()
    expect(screen.getAllByRole('button', { name: 'Tạo ca bảo vệ' })).toHaveLength(1)
  })

  it('W1: sinh viên chỉ khớp giờ không tính vào ca, nằm ở khối chưa thuộc ca và vẫn gỡ, chuyển được', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue(
      schedule([
        student('a', 'Nguyễn Văn An', inFirstSession(1)),
        student('old', 'Phạm Dữ Liệu Cũ', { ...inFirstSession(2), sessionPublicId: null }),
      ]),
    )
    const user = userEvent.setup()
    renderBoard()

    const header = await screen.findByRole('button', { name: /^Ca A/ })
    expect(header).toHaveTextContent('1 SV')
    expect(screen.getByText(/1 sinh viên đã có giờ nhưng chưa thuộc ca nào/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Gỡ lịch - Phạm Dữ Liệu Cũ' })).toBeInTheDocument()

    // Chuyển được vào đúng ca đang trùng giờ
    await user.selectOptions(screen.getByRole('combobox', { name: 'Chuyển ca - Phạm Dữ Liệu Cũ' }), 's1')
    await waitFor(() => expect(api.scheduleDefenseSlot).toHaveBeenCalledTimes(1))
    expect(api.scheduleDefenseSlot.mock.calls[0].slice(0, 2)).toEqual([
      'old',
      { slotOrder: 2, room: '401', sessionPublicId: 's1' },
    ])
  })

  it('W2: thiếu ngày và phòng thì ghi Chưa cập nhật, không hiện dữ liệu viết cứng', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue({
      ...schedule([]),
      location: null,
      defenseStartTime: null,
      defenseEndTime: null,
    })
    renderBoard()

    expect(await screen.findByText('Chưa cập nhật phòng')).toBeInTheDocument()
    expect(screen.getByText(/Chưa cập nhật - Chưa cập nhật/)).toBeInTheDocument()
    expect(screen.queryByText(/28\/06\/2026|Hội thảo 302/)).not.toBeInTheDocument()
  })

  it('W3: tạo ca gồm cả sinh viên chưa thuộc ca và báo trước giờ cũ bị ghi đè', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue({
      ...schedule([
        student('b', 'Trần Thị Bình'),
        student('old', 'Phạm Dữ Liệu Cũ', { ...inFirstSession(2), sessionPublicId: null, canAutoAssign: true }),
        student('graded', 'Lê Đã Chấm', { ...inFirstSession(3), sessionPublicId: null, canAutoAssign: false }),
      ]),
      sessions: [],
    })
    const user = userEvent.setup()
    renderBoard()

    await user.click(await screen.findByRole('button', { name: 'Tạo ca bảo vệ' }))
    expect(screen.getByText(/1 sinh viên đang có giờ nhưng chưa thuộc ca nào: giờ cũ sẽ bị thay/)).toBeInTheDocument()
    expect(screen.getByText(/ghi đè giờ cũ/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Xác nhận tạo 2 ca' }))

    await waitFor(() => expect(api.autoCreateSessions).toHaveBeenCalledTimes(1))
    expect(
      api.autoCreateSessions.mock.calls[0][1].sessions.flatMap(
        (item: { defenseAssignmentPublicIds: string[] }) => item.defenseAssignmentPublicIds,
      ),
    ).toEqual(['b', 'old'])
  })

  it('W3: tạo ca chỉ check khung Hội đồng, ca ngoài mốc tổ chức bảo vệ không bị chặn', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue({
      ...schedule([student('b', 'Trần Thị Bình')]),
      sessions: [],
      deadlineStartAt: '2026-12-01T00:00:00',
      deadlineEndAt: '2026-12-10T12:00:00',
    })
    const user = userEvent.setup()
    renderBoard()

    await user.click(await screen.findByRole('button', { name: 'Tạo ca bảo vệ' }))

    // Ca 2 (13:00 – 17:00 ngày 10/12) nằm sau mốc nhưng vẫn trong khung Hội đồng
    expect(screen.getByLabelText('Giờ bắt đầu ca 2')).toHaveValue('13:00')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Xác nhận tạo 2 ca' })).toBeEnabled()
  })

  it('W5: ca vừa bị người khác sửa thì hiện thông báo của BE và tải lại lịch', async () => {
    api.updateDefenseSession.mockRejectedValue(new ApiError('Ca này vừa được người khác sửa.', 3213))
    const user = userEvent.setup()
    renderBoard()
    await user.click(await screen.findByRole('button', { name: 'Sửa giờ Ca A' }))
    fireEvent.change(screen.getByLabelText('Tên ca bảo vệ'), { target: { value: 'Ca sáng' } })

    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('vừa được người khác sửa')
    await waitFor(() => expect(api.getCouncilDefenseSchedule).toHaveBeenCalledTimes(2))
  })

  it('W6: ô chọn ca còn khóa cho tới khi tải xong dữ liệu mới', async () => {
    const user = userEvent.setup()
    renderBoard()
    const select = await screen.findByRole('combobox', { name: 'Xếp vào ca - Trần Thị Bình' })
    let finishReload: () => void = () => {}
    api.getCouncilDefenseSchedule.mockImplementation(
      () =>
        new Promise((resolve) => {
          finishReload = () => resolve(schedule([student('new', 'Trần Thị Bình')]))
        }),
    )

    await user.selectOptions(select, 's2')

    await waitFor(() => expect(api.getCouncilDefenseSchedule).toHaveBeenCalledTimes(2))
    expect(select).toBeDisabled()
    finishReload()
    await waitFor(() => expect(select).toBeEnabled())
  })

  it('W7: đổi số ca không làm mất phần đã chỉnh, ca thêm mới tránh giờ đang soạn', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue({
      ...schedule([student('b', 'Trần Thị Bình')]),
      sessions: [],
      defenseEndTime: '2026-12-20T17:00:00',
    })
    const user = userEvent.setup()
    renderBoard()
    await user.click(await screen.findByRole('button', { name: 'Tạo ca bảo vệ' }))
    fireEvent.change(screen.getByLabelText('Tên ca 2'), { target: { value: 'Ca chiều' } })
    fireEvent.change(screen.getByLabelText('Giờ bắt đầu ca 2'), { target: { value: '14:00' } })
    const count = screen.getByLabelText('Số ca')

    fireEvent.change(count, { target: { value: '1' } })
    expect(screen.queryByLabelText('Tên ca 2')).not.toBeInTheDocument()
    fireEvent.change(count, { target: { value: '3' } })

    expect(screen.getByLabelText('Tên ca 2')).toHaveValue('Ca chiều')
    expect(screen.getByLabelText('Giờ bắt đầu ca 2')).toHaveValue('14:00')
    expect(screen.getByLabelText('Ngày ca 3')).toHaveValue('2026-12-11')
    expect(screen.getByLabelText('Giờ bắt đầu ca 3')).toHaveValue('07:00')
  })

  it('R1, R2: gợi ý chỉ theo khung Hội đồng (bỏ qua mốc bảo vệ), mô tả đúng việc ghi đè', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue({
      ...schedule([student('b', 'Trần Thị Bình')]),
      sessions: [],
      defenseEndTime: '2026-12-20T17:00:00',
      deadlineStartAt: '2026-12-12T00:00:00',
      deadlineEndAt: '2026-12-31T23:59:00',
    })
    const user = userEvent.setup()
    renderBoard()

    await user.click(await screen.findByRole('button', { name: 'Tạo ca bảo vệ' }))

    // Hội đồng bắt đầu 08:00 10/12: ca 1 co lại từ 08:00, không đợi tới mốc 12/12
    expect(screen.getByLabelText('Ngày ca 1')).toHaveValue('2026-12-10')
    expect(screen.getByLabelText('Giờ bắt đầu ca 1')).toHaveValue('08:00')
    expect(screen.getByLabelText('Giờ bắt đầu ca 2')).toHaveValue('13:00')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Xác nhận tạo 2 ca' })).toBeEnabled()
    expect(screen.getByText(/sinh viên đã thuộc ca không bị thay đổi/)).toBeInTheDocument()
    expect(screen.queryByText(/sinh viên đã xếp không bị thay đổi/)).not.toBeInTheDocument()
  })

  it('sửa giờ ca: cảnh báo số SV bị đổi giờ và gửi đúng ca', async () => {
    const user = userEvent.setup()
    renderBoard()
    await user.click(await screen.findByRole('button', { name: 'Sửa giờ Ca A' }))

    const save = screen.getByRole('button', { name: 'Lưu thay đổi' })
    expect(save).toBeDisabled()
    expect(screen.queryByText(/sẽ đổi theo/)).not.toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Giờ bắt đầu'), { target: { value: '08:30' } })
    expect(screen.getByText(/Giờ bảo vệ của 1 sinh viên trong ca sẽ đổi theo/)).toBeInTheDocument()
    await user.click(save)

    await waitFor(() => expect(api.updateDefenseSession).toHaveBeenCalledTimes(1))
    expect(api.updateDefenseSession.mock.calls[0]).toEqual([
      'c1',
      's1',
      {
        session: { name: 'Ca A', sessionDate: '2026-12-10', startTime: '08:30', endTime: '10:00' },
        original: { name: 'Ca A', sessionDate: '2026-12-10', startTime: '08:00', endTime: '10:00' },
      },
    ])
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('xóa ca hiện popup xác nhận (không dùng confirm của trình duyệt); Hủy thì không xóa, xác nhận mới gọi API', async () => {
    const browserConfirm = vi.spyOn(window, 'confirm')
    api.deleteDefenseSession.mockReset().mockResolvedValue(undefined)
    const user = userEvent.setup()
    renderBoard()

    const deleteButtons = await screen.findAllByTitle('Xóa ca này')
    await user.click(deleteButtons[0])
    expect(screen.getByRole('dialog')).toHaveTextContent('Xóa ca bảo vệ')
    await user.click(screen.getByRole('button', { name: 'Hủy' }))
    expect(api.deleteDefenseSession).not.toHaveBeenCalled()

    await user.click(deleteButtons[0])
    await user.click(screen.getByRole('button', { name: 'Xóa ca' }))
    await waitFor(() => expect(api.deleteDefenseSession).toHaveBeenCalledWith('s1'))
    expect(browserConfirm).not.toHaveBeenCalled()
    browserConfirm.mockRestore()
  })

  it('sửa giờ ca ra ngoài khung lịch Hội đồng thì chặn ngay trên form', async () => {
    const user = userEvent.setup()
    renderBoard()
    await user.click(await screen.findByRole('button', { name: 'Sửa giờ Ca A' }))

    fireEvent.change(screen.getByLabelText('Giờ bắt đầu'), { target: { value: '07:30' } })
    expect(screen.getByRole('alert')).toHaveTextContent('Ngoài khung giờ của Hội đồng (08:00 10/12/2026 – 17:00 10/12/2026)')
    expect(screen.getByRole('button', { name: 'Lưu thay đổi' })).toBeDisabled()

    fireEvent.change(screen.getByLabelText('Giờ bắt đầu'), { target: { value: '08:00' } })
    fireEvent.change(screen.getByLabelText('Ngày diễn ra'), { target: { value: '2026-12-11' } })
    expect(screen.getByRole('alert')).toHaveTextContent('Ngoài khung giờ của Hội đồng')
    expect(api.updateDefenseSession).not.toHaveBeenCalled()
  })

  it('sửa giờ ca chồng ca khác thì chặn; lỗi của BE hiện ngay trong hộp', async () => {
    api.updateDefenseSession.mockRejectedValue(new ApiError('Ca "Ca A" bị chồng giờ với sinh viên X', 3180, 409))
    const user = userEvent.setup()
    renderBoard()
    await user.click(await screen.findByRole('button', { name: 'Sửa giờ Ca A' }))
    const end = screen.getByLabelText('Giờ kết thúc')
    const save = screen.getByRole('button', { name: 'Lưu thay đổi' })

    fireEvent.change(end, { target: { value: '10:30' } })
    expect(screen.getByRole('alert')).toHaveTextContent('Chồng giờ với "Ca B"')
    expect(save).toBeDisabled()

    fireEvent.change(end, { target: { value: '09:30' } })
    await user.click(save)

    expect(await screen.findByRole('alert')).toHaveTextContent('bị chồng giờ với sinh viên X')
    expect(screen.getByRole('dialog')).toBeInTheDocument()
  })

  it('sinh viên không sửa được thì khóa nút chuyển ca và nêu lý do', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue(
      schedule([student('a', 'Nguyễn Văn An', { ...inFirstSession(1), canSchedule: false })]),
    )
    const user = userEvent.setup()
    renderBoard()
    await user.click(await screen.findByRole('button', { name: /^Ca A/ }))

    const select = screen.getByRole('combobox', { name: 'Chuyển ca - Nguyễn Văn An' })
    expect(select).toBeDisabled()
    expect(select).toHaveAttribute('title', expect.stringContaining('Không đổi được ca'))
  })

  it('danh sách sinh viên chỉ hiện sinh viên đủ điều kiện bảo vệ', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue(
      schedule([
        student('b', 'Trần Thị Bình'),
        student('x', 'Lê Bảo Châu', { canSchedule: false, defenseStatus: 'ASSIGNED_TO_COUNCIL' }),
        student('y', 'Phạm Minh Đức', { canSchedule: false, defenseStatus: 'FAILED_REVIEW' }),
        student('a', 'Nguyễn Văn An', inFirstSession(1)),
      ]),
    )
    renderBoard()

    expect(await screen.findByText('Trần Thị Bình')).toBeInTheDocument()
    expect(screen.queryByText('Lê Bảo Châu')).not.toBeInTheDocument()
    expect(screen.queryByText('Phạm Minh Đức')).not.toBeInTheDocument()
    expect(screen.getByRole('tab', { name: /Tất cả\s*2/ })).toBeInTheDocument()
  })

  it('chia tự động chỉ gồm sinh viên chưa có ca và gửi đúng danh sách đã xem trước', async () => {
    api.getCouncilDefenseSchedule.mockResolvedValue({
      ...schedule([
        student('b', 'Trần Thị Bình'),
        student('c', 'Trần Hoàng Lâm'),
        student('x', 'Lê Bảo Châu', { canSchedule: false, defenseStatus: 'ASSIGNED_TO_COUNCIL' }),
        student('a', 'Nguyễn Văn An', inFirstSession(1)),
      ]),
      sessions: [],
    })
    const user = userEvent.setup()
    renderBoard()

    await user.click(await screen.findByRole('button', { name: 'Tạo ca bảo vệ' }))
    expect(screen.getAllByText('Xem trước: 1 SV')).toHaveLength(2)
    await user.click(screen.getByRole('button', { name: 'Xác nhận tạo 2 ca' }))

    await waitFor(() => expect(api.autoCreateSessions).toHaveBeenCalledTimes(1))
    expect(api.autoCreateSessions.mock.calls[0][1].sessions).toEqual([
      {
        session: { name: 'Ca 1', sessionDate: '2026-12-10', startTime: '08:00', endTime: '11:00' },
        defenseAssignmentPublicIds: ['b'],
      },
      {
        session: { name: 'Ca 2', sessionDate: '2026-12-10', startTime: '13:00', endTime: '17:00' },
        defenseAssignmentPublicIds: ['c'],
      },
    ])
  })
})
