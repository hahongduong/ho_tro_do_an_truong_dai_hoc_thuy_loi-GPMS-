import React from 'react'
import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/shared/components/ui'

interface UnsavedChangesDialogProps {
  open: boolean
  onStay: () => void
  onDiscard: () => void
}

/** Hỏi trước khi rời phiếu chấm còn nội dung chưa lưu */
export const UnsavedChangesDialog: React.FC<UnsavedChangesDialogProps> = ({ open, onStay, onDiscard }) => (
  <Dialog open={open} onOpenChange={(next) => !next && onStay()}>
    <DialogContent className="max-w-md">
      <DialogHeader>
        <DialogTitle>Phiếu chấm chưa lưu</DialogTitle>
        <DialogDescription className="text-xs text-slate-600">
          Điểm, nhận xét hoặc câu hỏi vừa nhập chưa được lưu. Nếu rời đi, các nội dung này sẽ mất.
        </DialogDescription>
      </DialogHeader>
      <DialogFooter>
        <Button type="button" variant="outline" onClick={onDiscard}>
          Bỏ thay đổi
        </Button>
        <Button type="button" onClick={onStay}>
          Ở lại
        </Button>
      </DialogFooter>
    </DialogContent>
  </Dialog>
)
