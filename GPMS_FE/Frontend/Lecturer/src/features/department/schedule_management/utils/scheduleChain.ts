import type { SchedulePhase, ScheduleEventItem } from '../types';

/**
 * Các mốc là 1 chuỗi liên tục: Giao nhận -> Thực hiện -> Đánh giá, trong giai đoạn theo orderIndex.
 * Mốc sau mặc định bắt đầu đúng lúc mốc liền trước kết thúc.
 */
const PHASE_ORDER: Record<SchedulePhase, number> = { assignment: 0, execution: 1, evaluation: 2 };

export function sortChain(events: ScheduleEventItem[]): ScheduleEventItem[] {
  return [...events].sort(
    (a, b) => PHASE_ORDER[a.phase] - PHASE_ORDER[b.phase] || a.orderIndex - b.orderIndex,
  );
}

/** So sánh theo phút ("YYYY-MM-DDTHH:mm"), không đi qua Date để tránh lệch múi giờ */
export const toMinute = (value: string): string => value.replace(' ', 'T').slice(0, 16);

export function previousOf(events: ScheduleEventItem[], id: string): ScheduleEventItem | undefined {
  const chain = sortChain(events);
  const index = chain.findIndex((e) => e.id === id);
  return index > 0 ? chain[index - 1] : undefined;
}

/** Mốc gần nhất phía trước đang có giờ kết thúc; mốc ở giữa chưa đặt giờ không làm đứt chuỗi */
export function previousEndOf(events: ScheduleEventItem[], id: string): ScheduleEventItem | undefined {
  const chain = sortChain(events);
  const index = chain.findIndex((e) => e.id === id);
  return chain.slice(0, Math.max(index, 0)).reverse().find((e) => e.rawEnd);
}

/** Giờ bắt đầu tự điền cho mốc chưa lưu giờ bắt đầu: giờ kết thúc ĐÃ LƯU của mốc liền trước */
export function suggestedStart(events: ScheduleEventItem[], id: string): string {
  const item = events.find((e) => e.id === id);
  if (!item || item.rawStart) return '';
  return previousOf(events, id)?.rawEnd ?? '';
}

/**
 * Được lưu mốc chưa có giờ kết thúc (mốc mở từ giờ bắt đầu, chưa có hạn cuối) khi mốc chưa từng có giờ kết thúc.
 * Mốc đầu chuỗi phải nhập đủ; giờ kết thúc đã lưu không được xóa (BE chặn giống vậy).
 */
export function canLeaveEndBlank(events: ScheduleEventItem[], id: string): boolean {
  const chain = sortChain(events);
  const index = chain.findIndex((e) => e.id === id);
  return index > 0 && !chain[index].rawEnd;
}

export interface ScheduleChange {
  item: ScheduleEventItem;
  rawStart: string;
  /** '' = chưa có hạn cuối, hoặc (khi plan chưa complete) còn chờ người dùng nhập giờ kết thúc mới */
  rawEnd: string;
}

/** Mốc bị dời có giờ kết thúc cũ không còn hợp lệ: bắt buộc nhập giờ mới */
export interface RequiredEnd {
  item: ScheduleEventItem;
  /** Giờ bắt đầu mới của mốc, giờ kết thúc phải sau mốc này */
  rawStart: string;
  value: string;
}

export interface SavePlan {
  /** Mốc đang lưu và mọi mốc phía sau bị ảnh hưởng, gửi trong cùng 1 request */
  changes: ScheduleChange[];
  requiredEnds: RequiredEnd[];
  /** true khi mọi giờ kết thúc cần nhập đều hợp lệ, được phép lưu */
  complete: boolean;
}

export type SavePlanResult =
  | { error: { kind: 'missing' | 'order' | 'previous'; previous?: ScheduleEventItem } }
  | { plan: SavePlan };

/**
 * newEnds: giờ kết thúc người dùng nhập cho các mốc bị dời (khóa là id mốc). Giờ mới của 1 mốc có thể kéo theo
 * mốc sau nữa, nên xét lần lượt tới mốc đầu tiên không bị ảnh hưởng.
 */
export function planSave(
  events: ScheduleEventItem[],
  id: string,
  rawStart: string,
  rawEnd: string,
  newEnds: Record<string, string> = {},
): SavePlanResult {
  const chain = sortChain(events);
  const index = chain.findIndex((e) => e.id === id);
  const item = chain[index];
  if (!rawStart || (!rawEnd && !canLeaveEndBlank(events, id))) return { error: { kind: 'missing' } };
  if (rawEnd && toMinute(rawStart) >= toMinute(rawEnd)) return { error: { kind: 'order' } };
  const previous = previousEndOf(events, id);
  if (previous && toMinute(rawStart) < toMinute(previous.rawEnd)) {
    return { error: { kind: 'previous', previous } };
  }

  const changes: ScheduleChange[] = [{ item, rawStart, rawEnd }];
  const requiredEnds: RequiredEnd[] = [];
  let complete = true;
  // Mốc vừa đổi giờ kết thúc, cùng giờ kết thúc cũ và mới của nó
  let currentOldEnd = item.rawEnd;
  let currentNewEnd = rawEnd;
  // false khi đã đi qua mốc chưa có giờ: chỉ mốc LIỀN SAU mới tự đi theo giờ kết thúc cũ
  let isAdjacent = true;

  // Mốc đang lưu chưa có giờ kết thúc thì không kéo theo mốc nào
  for (let i = index + 1; rawEnd && i < chain.length; i++) {
    const next = chain[i];
    if (!next.rawStart) {
      isAdjacent = false;
      continue;
    }

    const nextStart = toMinute(next.rawStart);
    const newEnd = toMinute(currentNewEnd);
    const oldEnd = currentOldEnd ? toMinute(currentOldEnd) : '';
    // Chưa sửa tay (đang bằng giờ kết thúc cũ) thì đi theo giờ mới; đã sửa tay mà vẫn hợp lệ thì giữ
    const followsPrevious = isAdjacent && oldEnd !== '' && oldEnd !== newEnd && nextStart === oldEnd;
    if (!followsPrevious && nextStart >= newEnd) {
      // Mốc này giữ nguyên; nếu nó chưa có giờ kết thúc thì các mốc sau vẫn phải xét với giờ hiện tại
      if (next.rawEnd) break;
      isAdjacent = false;
      continue;
    }

    const movedStart = currentNewEnd;
    if (!next.rawEnd) {
      // Chưa từng đặt giờ kết thúc: chỉ dời giờ bắt đầu, vẫn để trống; các mốc sau vẫn xét với giờ hiện tại
      changes.push({ item: next, rawStart: movedStart, rawEnd: '' });
      isAdjacent = false;
      continue;
    }
    if (toMinute(next.rawEnd) > newEnd) {
      // Giờ kết thúc giữ nguyên nên các mốc sau không bị ảnh hưởng
      changes.push({ item: next, rawStart: movedStart, rawEnd: next.rawEnd });
      break;
    }

    const value = newEnds[next.id] ?? '';
    const isValid = value !== '' && toMinute(value) > newEnd;
    changes.push({ item: next, rawStart: movedStart, rawEnd: isValid ? value : '' });
    requiredEnds.push({ item: next, rawStart: movedStart, value });
    if (!isValid) {
      complete = false;
      break;
    }
    currentOldEnd = next.rawEnd;
    currentNewEnd = value;
    isAdjacent = true;
  }

  return { plan: { changes, requiredEnds, complete } };
}
