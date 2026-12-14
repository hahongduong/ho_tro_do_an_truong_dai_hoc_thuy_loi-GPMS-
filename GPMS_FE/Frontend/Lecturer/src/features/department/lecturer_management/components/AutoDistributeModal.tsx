import { useMemo } from 'react'
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogDescription,
  DialogFooter,
} from '@/shared/components/ui/dialog'
import { Button } from '@/shared/components/ui/button'
import { Badge } from '@/shared/components/ui/badge'
import {
  Sparkles,
  CheckCircle2,
  Users,
  ArrowRight,
  Loader2,
} from 'lucide-react'
import type {
  CommentingLecturer,
  StudentAssignment,
} from '../types/commenting.types'
import { calculateDistributionPreviewSummary } from '../utils/commenting.mapper'

interface AutoDistributeModalProps {
  isOpen: boolean
  onClose: () => void
  onConfirm: () => void
  isLoading: boolean
  lecturers: CommentingLecturer[]
  previewAssignments: StudentAssignment[]
}

export function AutoDistributeModal({
  isOpen,
  onClose,
  onConfirm,
  isLoading,
  lecturers,
  previewAssignments,
}: AutoDistributeModalProps) {
  // Bảng thống kê biến động số lượng nhận xét của từng giảng viên
  const summary = useMemo(() => {
    return calculateDistributionPreviewSummary(lecturers, previewAssignments)
  }, [lecturers, previewAssignments])

  return (
    <Dialog open={isOpen} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-4xl max-h-[90vh] flex flex-col p-0 overflow-hidden">
        {/* Header */}
        <DialogHeader className="p-6 pb-4 border-b border-slate-200 bg-white">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-xl bg-blue-50 text-[#1565C0] border border-blue-100">
              <Sparkles className="w-5 h-5" />
            </div>
            <div>
              <DialogTitle className="text-[16px] font-bold text-slate-900">
                Xem trước kết quả phân công chia đều
              </DialogTitle>
              <DialogDescription className="text-[13px] text-slate-500 mt-0.5">
                Thuật toán cân bằng tải tự động chia đều {previewAssignments.length} sinh viên cho các giảng viên hợp lệ và loại trừ 100% trùng GVHD.
              </DialogDescription>
            </div>
          </div>
        </DialogHeader>

        {/* Content */}
        <div className="flex-1 overflow-y-auto p-6 space-y-6">
          {/* Thống kê biến động tải công việc */}
          <div>
            <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider mb-3 flex items-center gap-2">
              <Users className="w-4 h-4 text-[#1565C0]" />
              Cân đối tải công việc giữa các giảng viên
            </h4>
            <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3">
              {summary.map((item) => (
                <div
                  key={item.lecturerId}
                  className="p-3.5 rounded-lg border border-slate-200 bg-white hover:border-blue-300 transition-colors shadow-xs"
                >
                  <p className="font-medium text-slate-900 text-sm truncate" title={item.lecturerName}>
                    {item.lecturerName}
                  </p>
                  <p className="text-xs text-slate-500 truncate mb-2">{item.department}</p>
                  <div className="flex items-center justify-between text-xs pt-2 border-t border-slate-100">
                    <span className="text-slate-500">Đang nhận xét:</span>
                    <div className="flex items-center gap-1.5 font-semibold">
                      <span className="text-slate-700">{item.currentCount}</span>
                      <ArrowRight className="w-3 h-3 text-slate-400" />
                      <span className="text-[#1565C0] font-bold">{item.newCount}</span>
                      {item.diffCount > 0 && (
                        <span className="text-emerald-600 font-medium">(+{item.diffCount})</span>
                      )}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Danh sách phân công chi tiết */}
          <div>
            <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider mb-3">
              Danh sách sinh viên và GV nhận xét dự kiến ({previewAssignments.length})
            </h4>
            <div className="border border-slate-200 rounded-lg overflow-hidden max-h-72 overflow-y-auto">
              <table className="w-full text-left text-sm">
                <thead className="bg-slate-100 text-[11px] font-bold tracking-wider text-slate-700 uppercase border-b border-slate-200 sticky top-0">
                  <tr>
                    <th className="py-2.5 px-3">MSSV</th>
                    <th className="py-2.5 px-3">Họ và tên</th>
                    <th className="py-2.5 px-3">Đề tài</th>
                    <th className="py-2.5 px-3">GV Hướng dẫn</th>
                    <th className="py-2.5 px-3">GV Nhận xét (Dự kiến)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 bg-white">
                  {previewAssignments.map((s) => (
                    <tr key={s.id} className="hover:bg-blue-50/40">
                      <td className="py-2.5 px-3 font-mono text-xs font-semibold text-slate-700">
                        {s.studentCode}
                      </td>
                      <td className="py-2.5 px-3 font-medium text-slate-900">{s.studentName}</td>
                      <td className="py-2.5 px-3 text-xs text-slate-600 max-w-xs truncate" title={s.topicTitle}>
                        {s.topicTitle}
                      </td>
                      <td className="py-2.5 px-3 text-xs text-slate-600">{s.supervisorName}</td>
                      <td className="py-2.5 px-3 text-xs">
                        <Badge variant="outline" className="bg-blue-50 text-blue-700 border-blue-200 font-medium">
                          {s.commentingLecturerName}
                        </Badge>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Footer */}
        <DialogFooter className="p-4 px-6 border-t border-slate-200 bg-slate-50 flex items-center justify-between sm:justify-between">
          <p className="text-xs text-slate-500">
            Dữ liệu sẽ chỉ được lưu chính thức khi bạn nhấn nút "Xác nhận lưu".
          </p>
          <div className="flex items-center gap-2">
            <Button variant="outline" onClick={onClose} disabled={isLoading}>
              Hủy bỏ
            </Button>
            <Button
              className="h-9 rounded-lg bg-[#1565C0] hover:bg-[#0D47A1] text-white font-semibold"
              onClick={onConfirm}
              disabled={isLoading}
            >
              {isLoading ? (
                <>
                  <Loader2 className="w-4 h-4 mr-2 animate-spin" />
                  Đang lưu...
                </>
              ) : (
                <>
                  <CheckCircle2 className="w-4 h-4 mr-1.5" />
                  Xác nhận lưu
                </>
              )}
            </Button>
          </div>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
