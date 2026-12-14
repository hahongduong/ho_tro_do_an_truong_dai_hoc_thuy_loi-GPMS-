import React from 'react';
import { CalendarCheck2, X } from 'lucide-react';

interface ConfirmSaveModalProps {
  isOpen: boolean;
  onClose: () => void;
  onConfirm: () => void;
  eventName: string;
  startDateDisplay: string;
  endDateDisplay: string;
  isSaving: boolean;
  /** Các mốc khác bị ảnh hưởng bởi lần lưu này */
  affected?: string[];
  /** Mốc bị dời phải nhập giờ kết thúc mới trước khi lưu */
  requiredEnds?: Array<{ id: string; name: string; startDisplay: string; value: string; error: string }>;
  onNewEndChange?: (id: string, value: string) => void;
  /** Khác rỗng: lưu sẽ mở lại chấm điểm hướng dẫn tới thời điểm này */
  gradingReopenUntil?: string;
  canConfirm?: boolean;
}

export const ConfirmSaveModal: React.FC<ConfirmSaveModalProps> = ({
  isOpen,
  onClose,
  onConfirm,
  eventName,
  startDateDisplay,
  endDateDisplay,
  isSaving,
  affected = [],
  requiredEnds = [],
  onNewEndChange,
  gradingReopenUntil = '',
  canConfirm = true,
}) => {
  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-[70] bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl w-full max-w-[500px] max-h-[92vh] shadow-2xl overflow-y-auto animate-in fade-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="px-6 py-4 border-b border-slate-200 flex items-center justify-between bg-slate-50/70">
          <h3 className="text-[16px] font-bold text-slate-900 flex items-center gap-2">
            <CalendarCheck2 className="w-5 h-5 text-[#1565C0]" />
            <span>Xác nhận thiết lập mốc thời gian</span>
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="text-slate-400 hover:text-slate-600 cursor-pointer p-1 rounded-md transition"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 text-[13px] text-slate-600 space-y-4">
          <p>Bạn có chắc chắn muốn lưu mốc thời gian này cho tiến độ đợt đồ án?</p>

          <div className="bg-blue-50/60 border border-blue-200/80 rounded-xl p-3.5 space-y-2">
            <div className="font-bold text-slate-900 text-sm">
              {eventName}
            </div>
            <div className="grid grid-cols-2 gap-2 text-xs pt-2 border-t border-blue-100">
              <div>
                <span className="text-slate-500 block mb-0.5">Thời gian bắt đầu:</span>
                <span className="font-bold text-[#1565C0] font-mono text-[12.5px]">
                  {startDateDisplay || '—'}
                </span>
              </div>
              <div>
                <span className="text-slate-500 block mb-0.5">Thời gian kết thúc:</span>
                <span className="font-bold text-[#1565C0] font-mono text-[12.5px]">
                  {endDateDisplay || '—'}
                </span>
              </div>
            </div>
          </div>

          {affected.length > 0 && (
            <div className="bg-amber-50 border border-amber-200 rounded-xl p-3.5 text-xs text-amber-900 space-y-1.5">
              <p className="font-bold">Mốc bị ảnh hưởng:</p>
              <ul className="list-disc pl-4 space-y-1">
                {affected.map((line) => (
                  <li key={line}>{line}</li>
                ))}
              </ul>
            </div>
          )}

          {requiredEnds.map((required) => (
            <div key={required.id} className="space-y-1">
              <label className="block text-xs font-bold text-slate-800" htmlFor={`new-end-${required.id}`}>
                Giờ kết thúc mới của "{required.name}" (bắt đầu {required.startDisplay})
              </label>
              <input
                id={`new-end-${required.id}`}
                type="datetime-local"
                value={required.value}
                onChange={(e) => onNewEndChange?.(required.id, e.target.value)}
                aria-invalid={Boolean(required.error)}
                className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs"
              />
              {required.error && (
                <p role="alert" className="text-xs font-bold text-[#DC2626]">
                  {required.error}
                </p>
              )}
            </div>
          ))}

          {gradingReopenUntil && (
            <p className="text-xs font-bold text-amber-900 bg-amber-50 border border-amber-300 rounded-xl p-3">
              Cảnh báo: điểm hướng dẫn đang khóa sẽ mở lại đến {gradingReopenUntil}.
            </p>
          )}

          <p className="text-xs text-slate-500 italic">
            * Sau khi lưu, mốc thời gian này sẽ được áp dụng cho toàn bộ giảng viên và sinh viên tham gia đợt đồ án.
          </p>
        </div>

        {/* Footer */}
        <div className="px-6 py-3.5 bg-slate-50 border-t border-slate-200 flex justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            disabled={isSaving}
            className="h-9 px-4 rounded-lg bg-white border border-slate-300 text-slate-700 text-xs font-bold hover:bg-slate-50 cursor-pointer transition disabled:opacity-50"
          >
            Hủy
          </button>
          <button
            type="button"
            onClick={onConfirm}
            disabled={isSaving || !canConfirm}
            className="h-9 px-5 rounded-lg bg-[#1565C0] hover:bg-[#0D47A1] text-white text-xs font-bold transition shadow-xs cursor-pointer flex items-center gap-2 disabled:opacity-50"
          >
            {isSaving ? 'Đang lưu...' : gradingReopenUntil ? 'Đồng ý mở lại và lưu' : 'Xác nhận'}
          </button>
        </div>
      </div>
    </div>
  );
};

