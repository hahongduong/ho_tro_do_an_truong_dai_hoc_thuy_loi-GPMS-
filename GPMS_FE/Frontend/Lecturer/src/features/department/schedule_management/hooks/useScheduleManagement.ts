import { useState, useEffect, useCallback, useMemo } from 'react';
import type { ScheduleEventItem, SchedulePhase } from '../types';
import { scheduleService } from '../services/schedule.service';
import { toast } from '@/shared/components/feedback/toast.store';
import { canLeaveEndBlank, planSave, previousEndOf, suggestedStart, toMinute, type SavePlan } from '../utils/scheduleChain';

/**
 * Định dạng ngày giờ chuẩn: HHhmm dd/mm/yyyy (ví dụ: 14h30 07/11/2026)
 * Trích xuất trực tiếp từ chuỗi thời gian để tránh lệch múi giờ (timezone drift)
 */
export function formatDisplayDate(val: string | null | undefined): string {
  if (!val) return '';
  const str = val.replace(' ', 'T');
  const match = str.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/);
  if (match) {
    const [, year, month, day, hours, minutes] = match;
    return `${hours}h${minutes} ${day}/${month}/${year}`;
  }
  const d = new Date(val);
  if (isNaN(d.getTime())) return '';
  const hours = String(d.getHours()).padStart(2, '0');
  const minutes = String(d.getMinutes()).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const year = d.getFullYear();
  return `${hours}h${minutes} ${day}/${month}/${year}`;
}

/**
 * Trả về chuỗi thời gian hiện tại định dạng ISO (YYYY-MM-DDTHH:mm) để chọn ngày hôm nay trước
 */
export function getTodayDateString(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  const hours = String(now.getHours()).padStart(2, '0');
  const minutes = String(now.getMinutes()).padStart(2, '0');
  return `${year}-${month}-${day}T${hours}:${minutes}`;
}

// "2026-08-15" / "2026-08-15T08:00" → "15/08/2026"
/**
 * Chuẩn hóa ngày về yyyy-MM-dd để so sánh theo chuỗi.
 * Nhận cả "01-08-2026" (định dạng dd-MM-yyyy BE trả cho học kỳ) lẫn "2026-08-01" / "2026-08-01T08:00".
 */
export function toIsoDay(val: string | null | undefined): string | undefined {
  if (!val) return undefined;
  const dmy = val.match(/^(\d{2})[-/](\d{2})[-/](\d{4})/);
  if (dmy) return `${dmy[3]}-${dmy[2]}-${dmy[1]}`;
  const ymd = val.match(/^(\d{4})-(\d{2})-(\d{2})/);
  return ymd ? `${ymd[1]}-${ymd[2]}-${ymd[3]}` : undefined;
}

const toDisplayDay = (val: string) => {
  const m = val.match(/^(\d{4})-(\d{2})-(\d{2})/);
  return m ? `${m[3]}/${m[2]}/${m[1]}` : val;
};

// Dòng mô tả từng mốc bị kéo theo (giá trị cũ -> mới)
function describeAffected(plan: SavePlan): string[] {
  const text = (value: string) => formatDisplayDate(value) || 'chưa nhập';
  return plan.changes.slice(1).map((change) => {
    const parts = [`bắt đầu ${text(change.item.rawStart)} → ${text(change.rawStart)}`];
    if (change.rawEnd !== change.item.rawEnd) {
      parts.push(`kết thúc ${formatDisplayDate(change.item.rawEnd) || 'trống'} → ${text(change.rawEnd)}`);
    }
    return `"${change.item.name}": ${parts.join('; ')}`;
  });
}

// Qua giờ kết thúc mốc này thì BE khóa chấm điểm hướng dẫn
const ADVISOR_LOCK_CODE = 'TO_CHUC_HOI_DONG_BAO_VE';

/** Lần lưu này dời giờ kết thúc đã qua sang tương lai: điểm hướng dẫn đang khóa sẽ mở lại tới giờ trả về */
function reopenedGradingEnd(plan: SavePlan): string {
  const change = plan.changes.find((c) => c.item.code === ADVISOR_LOCK_CODE);
  if (!change?.item.rawEnd || !change.rawEnd) return '';
  const now = getTodayDateString();
  return toMinute(change.item.rawEnd) < now && toMinute(change.rawEnd) >= now ? change.rawEnd : '';
}

export const useScheduleManagement = (
  selectedSemesterId: string,
  // Khoảng ngày của học kỳ (yyyy-MM-dd): BE chặn mốc nằm ngoài khoảng này (lỗi 3183)
  semesterRange?: { startDate: string | null; endDate: string | null },
) => {
  // Hoàn toàn không dùng data mẫu, khởi tạo mảng rỗng và lấy 100% từ Database
  const [events, setEvents] = useState<ScheduleEventItem[]>([]);
  const [currentPhase, setCurrentPhase] = useState<SchedulePhase>('assignment');
  const [loading, setLoading] = useState<boolean>(false);
  const [saving, setSaving] = useState<boolean>(false);

  // Map theo dõi các dòng đang được chỉnh sửa: Key là id mốc, Value là thời gian mới
  const [editedEvents, setEditedEvents] = useState<
    Map<string, { start: string; end: string; rawStart: string; rawEnd: string }>
  >(new Map());

  // Trạng thái phục vụ Modal Xác nhận Lưu
  const [pendingConfirm, setPendingConfirm] = useState<{
    item: ScheduleEventItem;
    rawStart: string;
    rawEnd: string;
    startDisplay: string;
    endDisplay: string;
    plan: SavePlan;
    /** Giờ kết thúc mới người dùng nhập cho các mốc bị dời */
    newEnds: Record<string, string>;
  } | null>(null);

  // Tải danh sách mốc thời hạn từ API Database
  const fetchSchedule = useCallback(async () => {
    if (!selectedSemesterId) return;
    setLoading(true);
    try {
      const data = await scheduleService.getSchedule(selectedSemesterId);
      
      const rawList: any[] = [];
      if (data) {
        if (Array.isArray(data.giaoNhanDeadlines)) rawList.push(...data.giaoNhanDeadlines);
        if (Array.isArray(data.thucHienDeadlines)) rawList.push(...data.thucHienDeadlines);
        if (Array.isArray(data.danhGiaDeadlines)) rawList.push(...data.danhGiaDeadlines);
      }

      if (rawList.length > 0) {
        const mapped: ScheduleEventItem[] = rawList.map((item: any) => {
          let phase: SchedulePhase = 'assignment';
          if (item.stage === 'THUC_HIEN') phase = 'execution';
          else if (item.stage === 'DANH_GIA') phase = 'evaluation';

          return {
            id: item.deadlineId,
            deadlineId: item.deadlineId,
            templateId: item.templateId,
            name: item.name,
            code: item.code,
            phase,
            stage: item.stage,
            orderIndex: item.orderIndex || 0,
            description: item.description,
            start: formatDisplayDate(item.startDate),
            end: formatDisplayDate(item.endDate),
            rawStart: item.startDate || '',
            rawEnd: item.endDate || '',
            status: item.status || 'NOT_STARTED',
          };
        });

        // Sắp xếp theo thứ tự orderIndex
        mapped.sort((a, b) => a.orderIndex - b.orderIndex);
        setEvents(mapped);
        setEditedEvents(new Map());
      } else {
        setEvents([]);
        setEditedEvents(new Map());
      }
    } catch {
      setEvents([]);
    } finally {
      setLoading(false);
    }
  }, [selectedSemesterId]);

  useEffect(() => {
    fetchSchedule();
  }, [fetchSchedule]);

  // Xử lý thay đổi ngày trên 1 dòng
  const handleDateChange = (eventId: string, field: 'start' | 'end', rawValue: string) => {
    const val = rawValue;
    setEditedEvents((prev) => {
      const item = events.find((e) => e.id === eventId);
      const existing = prev.get(eventId) || {
        start: item?.start || '',
        end: item?.end || '',
        rawStart: item?.rawStart || '',
        rawEnd: item?.rawEnd || '',
      };

      const updated = new Map(prev);
      if (field === 'start') {
        updated.set(eventId, {
          ...existing,
          rawStart: val,
          start: formatDisplayDate(val),
        });
      } else {
        updated.set(eventId, {
          ...existing,
          rawEnd: val,
          end: formatDisplayDate(val),
        });
      }
      return updated;
    });
  };

  // Hủy chỉnh sửa trên dòng
  const handleResetRow = (eventId: string) => {
    setEditedEvents((prev) => {
      const updated = new Map(prev);
      updated.delete(eventId);
      return updated;
    });
  };

  // Mở modal xác nhận trước khi lưu
  const handleOpenConfirm = (item: ScheduleEventItem) => {
    const edit = editedEvents.get(item.id);
    // Chưa nhập giờ bắt đầu thì dùng giờ tự điền từ mốc trước
    const rawStart = edit?.rawStart || item.rawStart || suggestedStart(events, item.id);
    const rawEnd = edit ? edit.rawEnd : item.rawEnd;

    // 1. Có giờ bắt đầu (và giờ kết thúc nếu bắt buộc), kết thúc sau bắt đầu, không bắt đầu trước khi mốc trước kết thúc
    const result = planSave(events, item.id, rawStart, rawEnd);
    if ('error' in result) {
      if (result.error.kind === 'missing') {
        toast.error(
          canLeaveEndBlank(events, item.id)
            ? 'Vui lòng nhập Thời gian bắt đầu!'
            : 'Vui lòng nhập đầy đủ Thời gian bắt đầu và Thời gian kết thúc!'
        );
      } else if (result.error.kind === 'order') {
        toast.error('Thời gian kết thúc phải diễn ra sau thời gian bắt đầu!');
      } else if (result.error.previous) {
        toast.error(
          `Thời gian bắt đầu không được sớm hơn thời gian kết thúc của "${result.error.previous.name}" (${formatDisplayDate(result.error.previous.rawEnd)})!`
        );
      }
      return;
    }

    // 2. Mốc phải nằm trong khoảng ngày của học kỳ (so theo ngày, giống BE)
    // BE trả ngày học kỳ dạng dd-MM-yyyy → đổi về yyyy-MM-dd mới so sánh chuỗi được với ngày của mốc
    const semStart = toIsoDay(semesterRange?.startDate);
    const semEnd = toIsoDay(semesterRange?.endDate);
    const startDay = rawStart.slice(0, 10);
    const endDay = rawEnd.slice(0, 10);
    if (
      (semStart && startDay < semStart) ||
      (semEnd && (startDay > semEnd || endDay > semEnd))
    ) {
      toast.error(
        `Thời gian của mốc phải nằm trong thời gian học kỳ (${semStart ? toDisplayDay(semStart) : '…'} – ${semEnd ? toDisplayDay(semEnd) : '…'})!`
      );
      return;
    }

    setPendingConfirm({
      item,
      rawStart,
      rawEnd,
      startDisplay: formatDisplayDate(rawStart),
      endDisplay: formatDisplayDate(rawEnd) || 'Chưa có hạn cuối',
      plan: result.plan,
      newEnds: {},
    });
  };

  // Nhập giờ kết thúc mới cho 1 mốc bị dời: tính lại, có thể kéo theo mốc sau nữa
  const handleNewEndChange = (eventId: string, value: string) => {
    setPendingConfirm((current) => {
      if (!current) return current;
      const newEnds = { ...current.newEnds, [eventId]: value };
      const result = planSave(events, current.item.id, current.rawStart, current.rawEnd, newEnds);
      return 'plan' in result ? { ...current, plan: result.plan, newEnds } : current;
    });
  };

  // Thông tin hiển thị trong hộp xác nhận, kèm lỗi của từng ô giờ kết thúc mới
  const semesterLastDay = toIsoDay(semesterRange?.endDate);
  const requiredEnds = (pendingConfirm?.plan.requiredEnds ?? []).map((required) => {
    let error = '';
    if (!required.value) {
      error = 'Vui lòng nhập giờ kết thúc mới';
    } else if (toMinute(required.value) <= toMinute(required.rawStart)) {
      error = 'Giờ kết thúc phải sau giờ bắt đầu mới';
    } else if (semesterLastDay && required.value.slice(0, 10) > semesterLastDay) {
      error = `Giờ kết thúc phải nằm trong học kỳ (đến ${toDisplayDay(semesterLastDay)})`;
    }
    return {
      id: required.item.id,
      name: required.item.name,
      startDisplay: formatDisplayDate(required.rawStart),
      value: required.value,
      error,
    };
  });
  const canSaveConfirm = Boolean(pendingConfirm?.plan.complete) && requiredEnds.every((r) => !r.error);
  const gradingReopenUntil = pendingConfirm ? reopenedGradingEnd(pendingConfirm.plan) : '';
  const affectedLines = pendingConfirm ? describeAffected(pendingConfirm.plan) : [];

  // Chuẩn hóa chuỗi thời gian gửi lên Backend (đảm bảo đúng định dạng ISO không bị lệch giờ)
  const formatPayloadDate = (val: string) => {
    if (!val) return '';
    const str = val.replace(' ', 'T');
    return str.length === 16 ? `${str}:00` : str;
  };

  // Xác nhận lưu mốc từ Modal vào Database (bảng semester_deadlines)
  const handleExecuteSave = async () => {
    if (!pendingConfirm || !selectedSemesterId || !canSaveConfirm) return;

    setSaving(true);
    try {
      await scheduleService.updateDeadlines({
        semesterId: selectedSemesterId,
        // Mốc đang lưu và mốc bị ảnh hưởng đi chung 1 request để BE lưu cùng transaction
        deadlines: pendingConfirm.plan.changes.map((change, index) => ({
          deadlineId: change.item.deadlineId,
          templateId: change.item.templateId,
          startDate: formatPayloadDate(change.rawStart),
          endDate: formatPayloadDate(change.rawEnd) || null,
          // Mốc bị kéo theo đang gia hạn thì giữ nguyên trạng thái gia hạn
          ...(index > 0 && change.item.status === 'EXTENDED'
            ? { status: change.item.status }
            : {}),
        })),
      });

      toast.success(`Đã lưu mốc thời gian: "${pendingConfirm.item.name}"`);
      // Xóa trạng thái edit của các dòng vừa lưu
      pendingConfirm.plan.changes.forEach((change) => handleResetRow(change.item.id));
      setPendingConfirm(null);
      await fetchSchedule();
    } catch (err: unknown) {
      // Interceptor trả ApiError (message = thông báo của BE); không ghi đè bằng câu chung chung
      toast.error(err instanceof Error && err.message ? err.message : 'Lỗi khi lưu mốc thời hạn');
    } finally {
      setSaving(false);
    }
  };

  // Danh sách hiển thị theo tab hiện tại: Hiển thị đầy đủ tất cả các mốc khởi tạo từ template
  // Những mốc chưa set ngày sẽ hiển thị ô trống (--/--/----), chỉ mốc nào set rồi mới hiện ngày
  const currentEvents = useMemo(() => {
    return events
      .filter((e) => e.phase === currentPhase)
      .map((e) => ({
        ...e,
        suggestedStart: suggestedStart(events, e.id),
        previousEnd: previousEndOf(events, e.id)?.rawEnd ?? '',
      }));
  }, [events, currentPhase]);

  // Đếm số lượng mốc trong từng giai đoạn
  const phaseCounts = useMemo(() => {
    return {
      assignment: events.filter((e) => e.phase === 'assignment').length,
      execution: events.filter((e) => e.phase === 'execution').length,
      evaluation: events.filter((e) => e.phase === 'evaluation').length,
    };
  }, [events]);

  return {
    events,
    currentEvents,
    currentPhase,
    setCurrentPhase,
    phaseCounts,
    loading,
    saving,
    editedEvents,
    pendingConfirm,
    setPendingConfirm,
    handleDateChange,
    handleResetRow,
    handleOpenConfirm,
    handleNewEndChange,
    requiredEnds,
    canSaveConfirm,
    gradingReopenUntil: formatDisplayDate(gradingReopenUntil),
    affectedLines,
    handleExecuteSave,
    fetchSchedule,
  };
};

