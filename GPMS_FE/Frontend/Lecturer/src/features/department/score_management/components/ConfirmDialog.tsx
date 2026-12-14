import { ConfirmDialog as SharedConfirmDialog, type ConfirmDialogProps } from '@/shared/components/ui'

/** Hộp xác nhận của màn cấu hình điểm: dùng hộp chung, nút mặc định là "Xóa" như trước */
export function ConfirmDialog({ confirmLabel = 'Xóa', ...props }: ConfirmDialogProps) {
  return <SharedConfirmDialog confirmLabel={confirmLabel} {...props} />
}
