import { act, renderHook, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ConfirmSaveModal } from '@/features/department/schedule_management/components/ConfirmSaveModal';
import { ScheduleTable } from '@/features/department/schedule_management/components/ScheduleTable';
import { useScheduleManagement } from '@/features/department/schedule_management/hooks/useScheduleManagement';
import {
  planSave,
  suggestedStart,
} from '@/features/department/schedule_management/utils/scheduleChain';
import type { ScheduleEventItem, SchedulePhase } from '@/features/department/schedule_management/types';

const api = vi.hoisted(() => ({ getSchedule: vi.fn(), updateDeadlines: vi.fn() }));
vi.mock('@/features/department/schedule_management/services/schedule.service', () => ({
  scheduleService: api,
}));

const event = (id: string, phase: SchedulePhase, orderIndex: number, rawStart = '', rawEnd = '') =>
  ({
    id,
    deadlineId: id,
    name: `Mốc ${id}`,
    phase,
    orderIndex,
    start: '',
    end: '',
    rawStart,
    rawEnd,
    status: 'NOT_STARTED',
  }) as ScheduleEventItem;

const at = (day: number, time = '08:00') => `2026-12-${String(day).padStart(2, '0')}T${time}:00`;

// A (giao nhận) -> B (thực hiện) -> C (đánh giá); truyền lộn xộn để kiểm tra sắp theo giai đoạn
const chain = (b: [string, string], c: [string, string] = ['', '']) => [
  event('C', 'evaluation', 1, ...c),
  event('A', 'assignment', 3, at(1), at(5)),
  event('B', 'execution', 1, ...b),
];

const changesOf = (result: ReturnType<typeof planSave>) => {
  if ('error' in result) throw new Error(result.error.kind);
  return result.plan.changes.map((c) => [c.item.id, c.rawStart, c.rawEnd]);
};

describe('suggestedStart', () => {
  it('lấy đúng giờ kết thúc đã lưu của mốc trước, kể cả khác giai đoạn', () => {
    expect(suggestedStart(chain(['', '']), 'B')).toBe(at(5));
  });

  it('mốc trước chưa có giờ kết thúc, hoặc mốc đã có giờ bắt đầu, thì không tự điền', () => {
    expect(suggestedStart(chain(['', '']), 'C')).toBe('');
    expect(suggestedStart(chain([at(7), '']), 'B')).toBe('');
    expect(suggestedStart(chain(['', '']), 'A')).toBe('');
  });
});

describe('planSave', () => {
  it('chặn bắt đầu sớm hơn mốc trước, cho phép bằng đúng giờ', () => {
    const events = chain(['', '']);

    expect(planSave(events, 'B', at(5, '07:59'), at(9))).toMatchObject({ error: { kind: 'previous' } });
    expect(changesOf(planSave(events, 'B', at(5), at(9)))).toEqual([['B', at(5), at(9)]]);
    expect(planSave(events, 'B', at(6), at(6))).toMatchObject({ error: { kind: 'order' } });
    expect(planSave(events, 'B', '', at(9))).toMatchObject({ error: { kind: 'missing' } });
  });

  it('mốc sau chưa từng có giờ kết thúc thì lưu được khi để trống', () => {
    expect(changesOf(planSave(chain(['', '']), 'B', at(5), ''))).toEqual([['B', at(5), '']]);
  });

  it('không được để trống ở mốc đầu chuỗi hoặc mốc đã lưu giờ kết thúc', () => {
    const first = [event('A', 'assignment', 1)];
    expect(planSave(first, 'A', at(1), '')).toMatchObject({ error: { kind: 'missing' } });
    expect(planSave(chain([at(5), at(10)]), 'B', at(5), '')).toMatchObject({ error: { kind: 'missing' } });
  });

  it('mốc bị dời chưa từng có giờ kết thúc thì chỉ dời giờ bắt đầu, không bắt nhập', () => {
    const result = planSave(chain([at(5), ''], [at(6), at(20)]), 'A', at(1), at(7));

    expect(changesOf(result)).toEqual([
      ['A', at(1), at(7)],
      ['B', at(7), ''],
      ['C', at(7), at(20)],
    ]);
    expect(result).toMatchObject({ plan: { complete: true, requiredEnds: [] } });
  });

  it('mốc sau chưa sửa tay thì đi theo giờ kết thúc mới, kể cả khi lùi sớm hơn', () => {
    const events = chain([at(5), at(10)]);

    expect(changesOf(planSave(events, 'A', at(1), at(4)))).toEqual([
      ['A', at(1), at(4)],
      ['B', at(4), at(10)],
    ]);
  });

  it('mốc sau đã sửa tay và vẫn hợp lệ thì giữ nguyên', () => {
    expect(changesOf(planSave(chain([at(8), at(10)]), 'A', at(1), at(7)))).toEqual([['A', at(1), at(7)]]);
  });

  it('mốc sau đã sửa tay nhưng sớm hơn giờ mới thì đặt bằng giờ mới', () => {
    expect(changesOf(planSave(chain([at(6), at(10)]), 'A', at(1), at(7)))).toEqual([
      ['A', at(1), at(7)],
      ['B', at(7), at(10)],
    ]);
  });

  it('giờ kết thúc mốc sau không còn hợp lệ thì bắt nhập giờ mới, chưa nhập thì chưa được lưu', () => {
    const events = chain([at(5), at(10)], [at(10), at(12)]);
    const result = planSave(events, 'A', at(1), at(11));

    expect(changesOf(result)).toEqual([
      ['A', at(1), at(11)],
      ['B', at(11), ''],
    ]);
    expect(result).toMatchObject({ plan: { complete: false, requiredEnds: [{ rawStart: at(11), value: '' }] } });
    // Giờ nhập không sau giờ bắt đầu mới thì vẫn chưa hoàn chỉnh
    expect(planSave(events, 'A', at(1), at(11), { B: at(11) })).toMatchObject({ plan: { complete: false } });
  });

  it('giờ mới nhập kéo theo mốc sau nữa cho tới khi hết mốc bị ảnh hưởng', () => {
    const events = chain([at(5), at(10)], [at(10), at(12)]);

    const second = planSave(events, 'A', at(1), at(11), { B: at(15) });
    expect(second).toMatchObject({ plan: { complete: false } });
    expect(changesOf(second).map((c) => c[0])).toEqual(['A', 'B', 'C']);

    const done = planSave(events, 'A', at(1), at(11), { B: at(15), C: at(20) });
    expect(done).toMatchObject({ plan: { complete: true } });
    expect(changesOf(done)).toEqual([
      ['A', at(1), at(11)],
      ['B', at(11), at(15)],
      ['C', at(15), at(20)],
    ]);
  });

  it('không đổi giờ kết thúc thì không kéo theo mốc sau', () => {
    expect(changesOf(planSave(chain([at(5), at(10)]), 'A', at(2), at(5)))).toHaveLength(1);
  });
});

const apiItem = (
  deadlineId: string,
  stage: string,
  orderIndex: number,
  startDate: string | null,
  endDate: string | null,
) => ({ deadlineId, templateId: `t-${deadlineId}`, name: `Mốc ${deadlineId}`, stage, orderIndex, startDate, endDate });

describe('useScheduleManagement', () => {
  beforeEach(() => {
    api.getSchedule.mockReset();
    api.updateDeadlines.mockReset().mockResolvedValue(undefined);
  });

  it('chỉ cần đặt giờ kết thúc cho mốc tự điền, gửi đúng giờ bắt đầu của mốc trước', async () => {
    api.getSchedule.mockResolvedValue({
      giaoNhanDeadlines: [apiItem('A', 'GIAO_NHAN', 3, at(1), at(5, '01:09'))],
      thucHienDeadlines: [apiItem('B', 'THUC_HIEN', 1, null, null)],
      danhGiaDeadlines: [],
    });
    const { result } = renderHook(() => useScheduleManagement('sem-1'));
    await waitFor(() => expect(result.current.events).toHaveLength(2));
    act(() => result.current.setCurrentPhase('execution'));
    expect(result.current.currentEvents[0].suggestedStart).toBe(at(5, '01:09'));

    act(() => result.current.handleDateChange('B', 'end', '2026-12-09T23:59'));
    act(() => result.current.handleOpenConfirm(result.current.currentEvents[0]));
    await act(() => result.current.handleExecuteSave());

    expect(api.updateDeadlines).toHaveBeenCalledWith({
      semesterId: 'sem-1',
      deadlines: [
        { deadlineId: 'B', templateId: 't-B', startDate: at(5, '01:09'), endDate: '2026-12-09T23:59:00' },
      ],
    });
  });

  it('lưu mốc tự điền khi để trống giờ kết thúc thì gửi endDate = null', async () => {
    api.getSchedule.mockResolvedValue({
      giaoNhanDeadlines: [apiItem('A', 'GIAO_NHAN', 3, at(1), at(5))],
      thucHienDeadlines: [apiItem('B', 'THUC_HIEN', 1, null, null)],
      danhGiaDeadlines: [],
    });
    const { result } = renderHook(() => useScheduleManagement('sem-1'));
    await waitFor(() => expect(result.current.events).toHaveLength(2));
    act(() => result.current.setCurrentPhase('execution'));

    act(() => result.current.handleOpenConfirm(result.current.currentEvents[0]));
    expect(result.current.pendingConfirm?.endDisplay).toBe('Chưa có hạn cuối');
    await act(() => result.current.handleExecuteSave());

    expect(api.updateDeadlines.mock.calls[0][0].deadlines).toEqual([
      { deadlineId: 'B', templateId: 't-B', startDate: at(5), endDate: null },
    ]);
  });

  it('lưu mốc trước gửi kèm mốc bị ảnh hưởng trong cùng 1 request', async () => {
    api.getSchedule.mockResolvedValue({
      giaoNhanDeadlines: [
        apiItem('A', 'GIAO_NHAN', 1, at(1), at(5)),
        apiItem('B', 'GIAO_NHAN', 2, at(5), at(6)),
      ],
      thucHienDeadlines: [],
      danhGiaDeadlines: [],
    });
    const { result } = renderHook(() => useScheduleManagement('sem-1'));
    await waitFor(() => expect(result.current.events).toHaveLength(2));

    act(() => result.current.handleDateChange('A', 'end', '2026-12-07T08:00'));
    act(() => result.current.handleOpenConfirm(result.current.currentEvents[0]));
    expect(result.current.canSaveConfirm).toBe(false);
    // Chưa nhập giờ kết thúc mới thì không gửi gì
    await act(() => result.current.handleExecuteSave());
    expect(api.updateDeadlines).not.toHaveBeenCalled();

    act(() => result.current.handleNewEndChange('B', '2026-12-09T08:00'));
    expect(result.current.canSaveConfirm).toBe(true);
    await act(() => result.current.handleExecuteSave());

    expect(api.updateDeadlines.mock.calls[0][0].deadlines).toEqual([
      { deadlineId: 'A', templateId: 't-A', startDate: at(1), endDate: '2026-12-07T08:00:00' },
      { deadlineId: 'B', templateId: 't-B', startDate: '2026-12-07T08:00:00', endDate: '2026-12-09T08:00:00' },
    ]);
  });
});

describe('mốc ở giữa chưa đặt giờ (V4)', () => {
  // A có giờ (kết thúc ngày 5), B chưa đặt, C có giờ
  const gap = (c: [string, string]) => chain(['', ''], c);

  it('mốc sau vẫn không được bắt đầu sớm hơn giờ kết thúc gần nhất phía trước', () => {
    const events = gap([at(7), at(9)]);

    expect(planSave(events, 'C', at(3), at(9))).toMatchObject({ error: { kind: 'previous' } });
    expect(changesOf(planSave(events, 'C', at(5), at(9)))).toEqual([['C', at(5), at(9)]]);
    // Giờ bắt đầu tự điền vẫn chỉ lấy từ mốc liền trước
    expect(suggestedStart(gap(['', '']), 'C')).toBe('');
  });

  it('kéo dài mốc trước thì mốc sau khoảng trống cũng bị dời', () => {
    const result = planSave(gap([at(7), at(20)]), 'A', at(1), at(10));

    expect(changesOf(result)).toEqual([
      ['A', at(1), at(10)],
      ['C', at(10), at(20)],
    ]);
  });

  it('đặt giờ cho mốc giữa vượt qua mốc sau thì mốc sau bị dời và phải nhập giờ mới', () => {
    const result = planSave(gap([at(7), at(9)]), 'B', at(5), at(12));

    expect(changesOf(result)).toEqual([
      ['B', at(5), at(12)],
      ['C', at(12), ''],
    ]);
    expect(result).toMatchObject({ plan: { complete: false } });
  });

  it('mốc sau khoảng trống không tự đi theo khi mốc trước kết thúc sớm hơn', () => {
    expect(changesOf(planSave(gap([at(5), at(9)]), 'A', at(1), at(3)))).toHaveLength(1);
  });
});

describe('mở lại chấm điểm hướng dẫn (V1)', () => {
  const day = (offset: number) => {
    const d = new Date(Date.now() + offset * 86_400_000);
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T08:00:00`;
  };

  it('gia hạn mốc trước làm mốc bảo vệ đã hết hạn bị dời: bắt nhập giờ mới và cảnh báo mở khóa', async () => {
    api.getSchedule.mockReset().mockResolvedValue({
      giaoNhanDeadlines: [],
      thucHienDeadlines: [],
      danhGiaDeadlines: [
        apiItem('PB', 'DANH_GIA', 3, day(-20), day(-10)),
        { ...apiItem('BV', 'DANH_GIA', 4, day(-10), day(-5)), code: 'TO_CHUC_HOI_DONG_BAO_VE' },
      ],
    });
    const { result } = renderHook(() => useScheduleManagement('sem-1'));
    await waitFor(() => expect(result.current.events).toHaveLength(2));
    act(() => result.current.setCurrentPhase('evaluation'));

    act(() => result.current.handleDateChange('PB', 'end', day(3).slice(0, 16)));
    act(() => result.current.handleOpenConfirm(result.current.currentEvents[0]));
    expect(result.current.canSaveConfirm).toBe(false);
    expect(result.current.gradingReopenUntil).toBe('');

    act(() => result.current.handleNewEndChange('BV', day(8).slice(0, 16)));

    expect(result.current.canSaveConfirm).toBe(true);
    expect(result.current.gradingReopenUntil).not.toBe('');
  });

  it('hộp xác nhận hiện cảnh báo và khóa nút khi chưa đủ giờ', () => {
    const props = {
      isOpen: true,
      onClose: vi.fn(),
      onConfirm: vi.fn(),
      eventName: 'Mốc PB',
      startDateDisplay: '',
      endDateDisplay: '',
      isSaving: false,
    };
    const { rerender } = render(
      <ConfirmSaveModal
        {...props}
        canConfirm={false}
        requiredEnds={[{ id: 'BV', name: 'Bảo vệ', startDisplay: 'x', value: '', error: 'Vui lòng nhập giờ kết thúc mới' }]}
      />,
    );
    expect(screen.getByRole('button', { name: 'Xác nhận' })).toBeDisabled();
    expect(screen.getByRole('alert')).toHaveTextContent('Vui lòng nhập giờ kết thúc mới');

    rerender(<ConfirmSaveModal {...props} gradingReopenUntil="23h59 25/12/2026" />);

    expect(screen.getByText(/điểm hướng dẫn đang khóa sẽ mở lại đến 23h59 25\/12\/2026/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Đồng ý mở lại và lưu' })).toBeEnabled();
  });
});

describe('ScheduleTable', () => {
  it('dòng có giờ tự điền chưa lưu: không hiện ghi chú, có nút Lưu và không có nút Hủy', () => {
    render(
      <ScheduleTable
        events={[{ ...event('B', 'execution', 1), suggestedStart: at(5), previousEnd: at(5) }]}
        editedEvents={new Map()}
        onDateChange={vi.fn()}
        onResetRow={vi.fn()}
        onSaveRow={vi.fn()}
        loading={false}
      />,
    );

    expect(screen.queryByText('Tự điền từ mốc trước, vẫn sửa được')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Lưu' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Hủy' })).not.toBeInTheDocument();
  });
});
