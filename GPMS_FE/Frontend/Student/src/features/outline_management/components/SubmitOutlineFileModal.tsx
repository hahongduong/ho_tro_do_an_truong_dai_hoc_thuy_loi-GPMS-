import React, { useRef, useState } from "react";
import {
  AlertCircle,
  FileText,
  FileUp,
  HardDrive,
  RefreshCw,
  Trash2,
  UploadCloud,
  X,
} from "lucide-react";
import { cn } from "@/shared/utils/cn";
import { validateOutlineFile } from "../services/outline.service";
import type { SubmitOutlineRequest } from "../types/outline.types";

interface SubmitOutlineFileModalProps {
  open: boolean;
  isSubmitting?: boolean;
  onClose: () => void;
  onSubmitFile: (payload: SubmitOutlineRequest) => void;
}

const formatFileSize = (bytes: number) => {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
};

const getFileExtension = (name: string) => {
  const dotIndex = name.lastIndexOf(".");
  return dotIndex >= 0 ? name.slice(dotIndex + 1).toUpperCase() : "FILE";
};

export const SubmitOutlineFileModal: React.FC<SubmitOutlineFileModalProps> = ({
  open,
  isSubmitting = false,
  onClose,
  onSubmitFile,
}) => {
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [fileError, setFileError] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [prevOpen, setPrevOpen] = useState(open);
  if (prevOpen !== open) {
    setPrevOpen(open);
    if (open) {
      setSelectedFile(null);
      setFileError(null);
    }
  }

  if (!open) return null;

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0] ?? null;
    if (!f) return;

    const validationError = validateOutlineFile(f);
    if (validationError) {
      setSelectedFile(null);
      setFileError(validationError);
      e.target.value = "";
      return;
    }

    setFileError(null);
    setSelectedFile(f);
  };

  const openFilePicker = () => fileInputRef.current?.click();

  const clearSelectedFile = () => {
    setSelectedFile(null);
    setFileError(null);
    if (fileInputRef.current) fileInputRef.current.value = "";
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget && !isSubmitting) onClose();
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="submit-outline-modal-title"
        className="bg-white rounded-2xl shadow-2xl ring-1 ring-slate-900/5 w-full max-w-lg overflow-hidden animate-in fade-in zoom-in-95 duration-150"
      >
        {/* Header */}
        <div className="px-6 pt-6 pb-4 flex items-start justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-xl bg-blue-50 ring-1 ring-blue-100 flex items-center justify-center shrink-0">
              <FileUp size={22} className="text-[#1565C0]" />
            </div>
            <div>
              <h3
                id="submit-outline-modal-title"
                className="text-base font-bold text-slate-900"
              >
                Tải lên tệp đề cương
              </h3>
              <p className="text-xs text-slate-500 mt-0.5">
                Chọn tệp đề cương để gửi cho giảng viên hướng dẫn
              </p>
            </div>
          </div>
          <button
            type="button"
            disabled={isSubmitting}
            onClick={onClose}
            aria-label="Đóng"
            className="text-slate-400 hover:text-slate-600 hover:bg-slate-100 disabled:opacity-40 disabled:cursor-not-allowed p-1.5 rounded-lg transition-colors cursor-pointer"
          >
            <X size={18} />
          </button>
        </div>

        {/* Body */}
        <div className="px-6 pb-6 space-y-4">
          <input
            ref={fileInputRef}
            type="file"
            accept=".pdf,.doc,.docx"
            disabled={isSubmitting}
            onChange={handleFileChange}
            className="hidden"
          />

          {selectedFile ? (
            <div className="rounded-xl border border-emerald-200 bg-emerald-50/50 p-4">
              <div className="flex items-center gap-3">
                <div className="w-11 h-11 rounded-lg bg-white ring-1 ring-emerald-200 flex flex-col items-center justify-center shrink-0">
                  <FileText size={18} className="text-emerald-600" />
                  <span className="text-[9px] font-bold text-emerald-700 leading-none mt-0.5">
                    {getFileExtension(selectedFile.name)}
                  </span>
                </div>
                <div className="min-w-0 flex-1">
                  <p
                    className="text-sm font-semibold text-slate-800 truncate"
                    title={selectedFile.name}
                  >
                    {selectedFile.name}
                  </p>
                  <p className="text-xs text-slate-500 mt-0.5">
                    {formatFileSize(selectedFile.size)} · Sẵn sàng để nộp
                  </p>
                </div>
                <div className="flex items-center gap-1 shrink-0">
                  <button
                    type="button"
                    disabled={isSubmitting}
                    onClick={openFilePicker}
                    title="Đổi tệp khác"
                    aria-label="Đổi tệp khác"
                    className="p-2 rounded-lg text-slate-500 hover:text-[#1565C0] hover:bg-white disabled:opacity-40 disabled:cursor-not-allowed transition-colors cursor-pointer"
                  >
                    <RefreshCw size={16} />
                  </button>
                  <button
                    type="button"
                    disabled={isSubmitting}
                    onClick={clearSelectedFile}
                    title="Bỏ tệp"
                    aria-label="Bỏ tệp"
                    className="p-2 rounded-lg text-slate-500 hover:text-rose-600 hover:bg-white disabled:opacity-40 disabled:cursor-not-allowed transition-colors cursor-pointer"
                  >
                    <Trash2 size={16} />
                  </button>
                </div>
              </div>
            </div>
          ) : (
            <button
              type="button"
              disabled={isSubmitting}
              onClick={openFilePicker}
              className={cn(
                "group w-full rounded-xl border-2 border-dashed px-6 py-8 flex flex-col items-center justify-center text-center transition-colors cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed",
                fileError
                  ? "border-red-300 bg-red-50/40 hover:border-red-400"
                  : "border-slate-300 bg-slate-50/60 hover:border-[#1565C0] hover:bg-blue-50/40",
              )}
            >
              <div
                className={cn(
                  "w-12 h-12 rounded-full flex items-center justify-center mb-3 transition-colors",
                  fileError
                    ? "bg-red-100 text-[#DC2626]"
                    : "bg-white ring-1 ring-slate-200 text-slate-500 group-hover:text-[#1565C0] group-hover:ring-blue-200",
                )}
              >
                <UploadCloud size={22} />
              </div>
              <p className="text-sm font-semibold text-slate-700">
                <span className="text-[#1565C0]">Nhấn để chọn tệp</span> từ máy
                tính
              </p>
              <p className="text-xs text-slate-500 mt-1">
                PDF, DOC hoặc DOCX · nhỏ hơn 10 MB
              </p>
            </button>
          )}

          {fileError && (
            <p
              role="alert"
              className="flex items-start gap-1.5 text-xs font-semibold text-[#DC2626]"
            >
              <AlertCircle size={14} className="shrink-0 mt-px" />
              <span>{fileError}</span>
            </p>
          )}

          {/* Quy định tải lên */}
          <div className="rounded-xl border border-slate-200 divide-y divide-slate-100 text-xs">
            <div className="flex items-center gap-3 px-4 py-2.5">
              <FileText size={15} className="text-slate-400 shrink-0" />
              <span className="text-slate-500 w-28 shrink-0">Định dạng</span>
              <span className="font-semibold text-slate-700">
                .pdf, .doc, .docx
              </span>
            </div>
            <div className="flex items-center gap-3 px-4 py-2.5">
              <HardDrive size={15} className="text-slate-400 shrink-0" />
              <span className="text-slate-500 w-28 shrink-0">Dung lượng</span>
              <span className="font-semibold text-slate-700">
                Nhỏ hơn 10 MB
              </span>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="px-6 py-4 bg-slate-50 border-t border-slate-200 flex items-center justify-end gap-2">
          <button
            type="button"
            disabled={isSubmitting}
            onClick={onClose}
            className="px-4 h-9 rounded-lg text-xs font-semibold text-slate-700 bg-white border border-slate-300 hover:bg-slate-100 disabled:opacity-50 disabled:cursor-not-allowed transition-colors cursor-pointer"
          >
            Hủy
          </button>
          <button
            type="button"
            disabled={!selectedFile || isSubmitting}
            onClick={() => {
              if (selectedFile) {
                onSubmitFile({
                  file: selectedFile,
                });
              }
            }}
            className="inline-flex items-center gap-1.5 px-5 h-9 rounded-lg text-xs font-bold uppercase tracking-wide transition-colors bg-[#1565C0] text-white hover:bg-[#0D47A1] shadow-xs cursor-pointer disabled:bg-slate-200 disabled:text-slate-400 disabled:shadow-none disabled:cursor-not-allowed"
          >
            {isSubmitting && <RefreshCw size={14} className="animate-spin" />}
            {isSubmitting ? "Đang nộp..." : "Nộp đề cương"}
          </button>
        </div>
      </div>
    </div>
  );
};
