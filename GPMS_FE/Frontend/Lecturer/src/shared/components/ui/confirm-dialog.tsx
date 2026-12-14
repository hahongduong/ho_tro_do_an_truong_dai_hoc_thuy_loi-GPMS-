import { Button } from './button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from './dialog'

export interface ConfirmDialogProps {
  open: boolean
  title: string
  description: string
  confirmLabel?: string
  /** 'destructive' cho thao tác xóa / gỡ / hủy, 'default' cho thao tác thường */
  confirmVariant?: 'destructive' | 'default'
  /** Đang gọi API → khóa nút, đổi chữ */
  isPending?: boolean
  /** Chưa đủ điều kiện xác nhận → khóa riêng nút xác nhận */
  confirmDisabled?: boolean
  onConfirm: () => void
  onCancel: () => void
}

/** Hộp xác nhận (popup) dùng chung, thay cho `window.confirm()` / `alert()` của trình duyệt */
export function ConfirmDialog({
  open,
  title,
  description,
  confirmLabel = 'Xác nhận',
  confirmVariant = 'destructive',
  isPending = false,
  confirmDisabled = false,
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  return (
    <Dialog open={open} onOpenChange={(value) => !value && !isPending && onCancel()}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle className="pr-6 text-slate-900!">{title}</DialogTitle>
          <DialogDescription className="leading-relaxed">{description}</DialogDescription>
        </DialogHeader>
        <DialogFooter className="mt-2">
          <Button type="button" variant="ghost" disabled={isPending} onClick={onCancel}>
            Hủy
          </Button>
          <Button type="button" variant={confirmVariant} disabled={isPending || confirmDisabled} onClick={onConfirm}>
            {isPending ? 'Đang xử lý...' : confirmLabel}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
