import { useRef } from "react";
import { LecturerSectionTabs } from '@/features/lecturer/layouts';
import {
  ChevronLeft,
  ChevronRight,
  Clock,
  Download,
  Inbox,
  MessageSquare,
  Search,
  UserCheck,
} from "lucide-react";
import { Button, Input, Select, Skeleton } from "@/shared/components/ui";
import {
  formatDate,
  formatStudentDocumentDisplayName,
  parseDate,
} from "@/shared/utils";
import { OutlineClassroomPreviewModal } from "../components/OutlineClassroomPreviewModal";
import {
  ApproveOutlineModal,
  OutlineFeedbackModal,
  OutlineHistoryModal,
  RejectOutlineModal,
} from "../components/OutlineReviewModals";
import { useOutlineReview } from "../hooks/useOutlineReview";
import type {
  OutlineDeadlineInfo,
  OutlineTabStatus,
  ThesisOutlineResponse,
} from "../types/outlineReview.types";
import {
  getOutlineStatusBadgeClass,
  getOutlineStatusLabel,
} from "../utils/outlineReview.utils";

function getRemainingTime(endDate: string): string {
  const end = parseDate(endDate);
  if (!end) return "Không xác định thời hạn";

  const diff = end.getTime() - Date.now();
  if (diff <= 0) return "Đã hết hạn";

  const totalHours = Math.floor(diff / (1000 * 60 * 60));
  if (totalHours < 24) {
    return `Còn ${Math.max(1, totalHours)} giờ`;
  }

  const totalDays = Math.ceil(diff / (1000 * 60 * 60 * 24));
  return `Còn ${totalDays} ngày`;
}

// Phần trạng thái hiển thị sau dấu gạch đứng của nhãn "Hạn review"
function getOutlineDeadlineStatusText(deadline: OutlineDeadlineInfo): string {
  switch (deadline.status) {
    case "NOT_STARTED":
      return deadline.startDate
        ? `Mở từ ${formatDate(deadline.startDate, "short")}`
        : "Chưa đến thời gian review";
    case "OPEN":
      return deadline.endDate ? getRemainingTime(deadline.endDate) : "Đang mở";
    case "EXTENDED":
      return "Đang gia hạn chấm";
    case "CLOSED":
      return "Đã hết hạn";
    default:
      return "Chưa có";
  }
}

// Tooltip giữ lại thông tin chi tiết như nhãn cũ
function getOutlineDeadlineTooltip(deadline: OutlineDeadlineInfo): string {
  switch (deadline.status) {
    case "NOT_CONFIGURED":
      return "Chưa cấu hình thời hạn nộp & duyệt đề cương cho học kỳ này";
    case "EXTENDED":
      return "Đang trong thời gian gia hạn chấm của giảng viên";
    case "CLOSED":
      return "Đã hết hạn thẩm định đề cương. Vui lòng liên hệ Trưởng bộ môn để được gia hạn chấm";
    default:
      return deadline.label;
  }
}

export default function OutlineReviewPage() {
  const {
    semesters,
    semestersLoading,
    selectedSemesterId,
    setSelectedSemesterId,
    selectedSemester,
    academicYears,
    termsOfYear,
    handleAcademicYearChange,
    deadlineInfo,
    deadlineLoading,
    activeRole,
    setActiveRole,
    tabStatus,
    setTabStatus,
    searchQuery,
    setSearchQuery,
    currentPage,
    setCurrentPage,
    totalPages,
    counts,
    badges,
    filtered,
    pageData,
    isLoading,
    readOutlineIds,
    previewItem,
    setPreviewItem,
    approveItem,
    setApproveItem,
    rejectItem,
    setRejectItem,
    feedbackItem,
    setFeedbackItem,
    historyItem,
    setHistoryItem,
    handleUnlockRead,
    handleDownloadOutline,
    handleClickApprove,
    handleClickReject,
    handleConfirmApprove,
    handleConfirmReject,
    handleSaveFeedback,
    isReviewing,
    isSubmittingFeedback,
  } = useOutlineReview();

  const scrollContainerRef = useRef<HTMLDivElement>(null);

  const showStatusCol = tabStatus !== "UNSUBMITTED" && tabStatus !== "PENDING";
  const showActionCol =
    tabStatus !== "UNSUBMITTED" &&
    !(
      activeRole === "reviewer" &&
      (tabStatus === "APPROVED" ||
        tabStatus === "REQUEST_CHANGES" ||
        tabStatus === "REJECTED")
    );
  const tableColSpan = 4 + (showStatusCol ? 1 : 0) + (showActionCol ? 1 : 0);

  const handlePageChange = (nextPage: number) => {
    setCurrentPage(nextPage);
    scrollContainerRef.current?.scrollTo({ top: 0, behavior: "smooth" });
  };

  const statusTabs: Array<{
    status: OutlineTabStatus;
    label: string;
    count: number;
    badgeClass: string;
  }> = [
      {
        status: "PENDING",
        label: "Chưa duyệt",
        count: counts.pending,
        badgeClass: "bg-amber-100 text-amber-800",
      },
      {
        status: "UNSUBMITTED",
        label: "Chưa nộp",
        count: counts.unsubmitted,
        badgeClass: "bg-slate-100 text-slate-700",
      },
      {
        status: "APPROVED",
        label: "Đã duyệt",
        count: counts.approved,
        badgeClass: "bg-emerald-100 text-emerald-800",
      },
      {
        status: "REQUEST_CHANGES",
        label: "Yêu cầu sửa",
        count: counts.requestChanges,
        badgeClass: "bg-sky-100 text-sky-800",
      },
      {
        status: "REJECTED",
        label: "Không đạt",
        count: counts.rejected,
        badgeClass: "bg-rose-100 text-rose-800",
      },
      {
        status: "",
        label: "Tất cả",
        count: counts.all,
        badgeClass: "bg-slate-100 text-slate-600",
      },
    ];

  return (
    <div
      className="flex-1 min-h-0 flex flex-col gap-3 select-none"
      style={{
        fontFamily:
          '"Inter", system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
      }}
    >
      {/* 1. Hàng trên: Năm học, Học kỳ, Tab vai trò GVHD / GVNX & Hạn review (đặt trực tiếp trên nền trang giống TBM) */}
      <div className="shrink-0 flex items-center justify-between gap-3 flex-wrap">
        <div className="flex flex-wrap items-center gap-3 lg:gap-4">
          <div className="flex flex-wrap items-center gap-2.5 shrink-0">
            <Select
              aria-label="Chọn năm học"
              containerClassName="w-auto"
              value={selectedSemester?.academicYear ?? ""}
              onChange={(e) => handleAcademicYearChange(e.target.value)}
              disabled={semestersLoading || academicYears.length === 0}
              className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
            >
              {academicYears.length === 0 ? (
                <option value="">Chưa có năm học</option>
              ) : (
                academicYears.map((year) => (
                  <option key={year} value={year}>
                    {year.replace("-", "–")}
                  </option>
                ))
              )}
            </Select>

            <Select
              aria-label="Chọn học kỳ"
              containerClassName="w-auto"
              value={selectedSemesterId}
              onChange={(e) => {
                setSelectedSemesterId(e.target.value);
                setCurrentPage(1);
              }}
              disabled={
                semestersLoading ||
                (termsOfYear.length === 0 && semesters.length === 0)
              }
              className="h-9 rounded-lg border-slate-300 bg-white pl-3 pr-8 text-[13px] font-semibold text-slate-700 hover:bg-slate-50 focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100 shadow-none"
            >
              {(selectedSemester?.academicYear ? termsOfYear : semesters).map(
                (sem) => (
                  <option key={sem.publicId} value={sem.publicId}>
                    {sem.term || sem.name}
                  </option>
                ),
              )}
            </Select>

            {/* Tab chuyển giữa các màn hình cùng nhóm menu */}
            <LecturerSectionTabs />
          </div>

          {/* Cụm Tab Vai trò chính: GVHD / GVNX (đồng bộ style thanh tab bên dưới) */}
          <div
            className="inline-flex min-w-max shrink-0 items-center gap-1.5 rounded-xl border border-slate-200/90 bg-slate-100 p-1"
            id="roleTabs"
          >
            <button
              type="button"
              data-role="guide"
              onClick={() => {
                setActiveRole("guide");
                setCurrentPage(1);
              }}
              className={`role-tab flex shrink-0 cursor-pointer items-center gap-2 whitespace-nowrap rounded-lg px-4 py-1.5 text-[13px] transition-all ${activeRole === "guide"
                ? "active bg-white font-bold text-[#1565C0] shadow-xs ring-1 ring-blue-200/80"
                : "bg-slate-200/85 font-medium text-slate-600 hover:bg-slate-300/75 hover:text-slate-900"
                }`}
            >
              <UserCheck
                className={`w-4 h-4 ${activeRole === "guide" ? "text-[#1565C0]" : "text-slate-500"}`}
              />
              <span>Sinh viên hướng dẫn</span>
              <span
                className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${activeRole === "guide"
                  ? "bg-[#E3F2FD] text-[#1565C0]"
                  : "bg-slate-300/80 text-slate-600"
                  }`}
                id="roleCountGuide"
              >
                {badges.guideTotal}
              </span>
            </button>

            <button
              type="button"
              data-role="reviewer"
              onClick={() => {
                setActiveRole("reviewer");
                setCurrentPage(1);
              }}
              className={`role-tab flex shrink-0 cursor-pointer items-center gap-2 whitespace-nowrap rounded-lg px-4 py-1.5 text-[13px] transition-all ${activeRole === "reviewer"
                ? "active bg-white font-bold text-[#1565C0] shadow-xs ring-1 ring-blue-200/80"
                : "bg-slate-200/85 font-medium text-slate-600 hover:bg-slate-300/75 hover:text-slate-900"
                }`}
            >
              <MessageSquare
                className={`w-4 h-4 ${activeRole === "reviewer" ? "text-[#1565C0]" : "text-slate-500"}`}
              />
              <span>Sinh viên phân công nhận xét</span>
              <span
                className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${activeRole === "reviewer"
                  ? "bg-[#E3F2FD] text-[#1565C0]"
                  : "bg-slate-300/80 text-slate-600"
                  }`}
                id="roleCountReviewer"
              >
                {badges.reviewerTotal}
              </span>
            </button>
          </div>
        </div>

        {/* Hạn review lấy động từ BE (SV_CHINH_SUA_NOP_LAI_DE_CUONG) */}
        <div
          className={`flex min-h-9 shrink-0 flex-wrap items-center gap-2 rounded-lg border px-3 py-1.5 text-[12px] font-semibold ${deadlineInfo.status === "CLOSED"
            ? "border-red-200 bg-red-50 text-red-700"
            : "border-amber-200 bg-amber-50 text-amber-800"
            }`}
          title={getOutlineDeadlineTooltip(deadlineInfo)}
        >
          <Clock size={16} />

          {deadlineLoading ? (
            <Skeleton className="h-4 w-32 bg-amber-200/70" />
          ) : deadlineInfo.status === "NOT_CONFIGURED" ? (
            <span>Hạn review: Chưa có</span>
          ) : (
            <>
              <span>
                Hạn review:{" "}
                <span className="font-bold">
                  {deadlineInfo.endDate
                    ? formatDate(deadlineInfo.endDate, "short")
                    : "Chưa có hạn cuối"}
                </span>
              </span>
              <span
                className={`h-4 w-px ${deadlineInfo.status === "CLOSED"
                  ? "bg-red-200"
                  : "bg-amber-300"
                  }`}
              />
              <span>{getOutlineDeadlineStatusText(deadlineInfo)}</span>
            </>
          )}
        </div>
      </div>

      {/* 2. Toolbar: Tabs trạng thái + Tìm kiếm */}
      <div className="shrink-0 flex flex-col md:flex-row items-stretch md:items-center justify-between gap-3">
        {/* Tabs trạng thái (đồng bộ chuẩn TBM) */}
        <div
          className="inline-flex min-w-max shrink-0 items-center gap-1.5 overflow-x-auto rounded-xl border border-slate-200/90 bg-slate-100 p-1"
          id="statusTabs"
        >
          {statusTabs.map((tab) => {
            const isActive = tabStatus === tab.status;
            return (
              <button
                key={tab.label}
                type="button"
                data-status={tab.status}
                data-active={isActive ? "true" : "false"}
                onClick={() => {
                  setTabStatus(tab.status);
                  setCurrentPage(1);
                }}
                className={`flex shrink-0 cursor-pointer items-center gap-2 whitespace-nowrap rounded-lg px-4 py-1.5 text-[13px] transition-all ${isActive
                  ? "bg-white font-bold text-[#1565C0] shadow-xs ring-1 ring-blue-200/80"
                  : "bg-slate-200/85 font-medium text-slate-600 hover:bg-slate-300/75 hover:text-slate-900"
                  }`}
              >
                <span>{tab.label}</span>
                <span
                  className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${isActive
                    ? "bg-[#E3F2FD] text-[#1565C0]"
                    : tab.status === "PENDING" && tab.count > 0
                      ? "bg-amber-100 text-amber-800"
                      : "bg-slate-300/80 text-slate-600"
                    }`}
                >
                  {tab.count}
                </span>
              </button>
            );
          })}
        </div>

        {/* Ô tìm kiếm sinh viên, đề tài */}
        <div className="relative min-w-[200px] flex-1">
          <Search
            size={16}
            className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400"
          />
          <Input
            type="text"
            id="searchInput"
            value={searchQuery}
            onChange={(e) => {
              setSearchQuery(e.target.value);
              setCurrentPage(1);
            }}
            placeholder="Tìm theo mã sinh viên, tên hoặc đề tài..."
            className="h-9 rounded-lg border-slate-300 bg-white pl-9 pr-3 text-[13px] text-slate-800 placeholder:text-[13px] shadow-none focus-visible:border-[#1565C0] focus-visible:ring-2 focus-visible:ring-blue-100"
          />
        </div>
      </div>

      {/* 3. Table Duyệt đề cương */}
      <div className="bg-white border border-slate-200/90 rounded-xl shadow-xs overflow-hidden flex-1 min-h-0 flex flex-col">
      <div
        id="tableScrollContainer"
        ref={scrollContainerRef}
        className="flex-1 min-h-0 overflow-auto"
      >
        {/* table-fixed: độ rộng cột cố định, header 2 tab (hướng dẫn / nhận xét) luôn thẳng hàng như nhau */}
        <table className="w-full min-w-[1000px] table-fixed border-collapse text-left">
          <thead className="sticky top-0 z-10 bg-slate-100">
            <tr className="border-b border-slate-200 text-[11px] font-bold uppercase tracking-wider whitespace-nowrap text-slate-700">
              <th className="px-4 py-4 font-bold w-14 text-center">STT</th>
              <th className="px-5 py-4 font-bold w-[190px]">Sinh viên</th>
              <th className="px-5 py-4 font-bold">Đề tài</th>
              <th className="py-4 pl-3 pr-5 font-bold w-[260px]">
                File đề cương &amp; thời gian nộp
              </th>
              {showStatusCol && (
                <th className="px-5 py-4 font-bold w-[200px]">Trạng thái</th>
              )}
              {showActionCol && (
                <th className="px-5 py-4 font-bold w-[200px] text-left">Thao tác</th>
              )}
            </tr>
          </thead>
          <tbody id="tableBody" className="divide-y divide-slate-100 bg-white">
            {isLoading ? (
              Array.from({ length: 5 }).map((_, i) => (
                <tr key={i}>
                  <td colSpan={tableColSpan} className="px-5 py-4">
                    <Skeleton className="h-6 w-full" />
                  </td>
                </tr>
              ))
            ) : pageData.length === 0 ? (
              <tr>
                <td colSpan={tableColSpan} className="px-5 py-16 text-center">
                  <div className="mx-auto mb-2 flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-400">
                    <Inbox className="h-6 w-6" />
                  </div>
                  <p className="text-[13px] font-medium text-slate-500">
                    Không tìm thấy đề cương nào trong mục này.
                  </p>
                </td>
              </tr>
            ) : (
              pageData.map((item: ThesisOutlineResponse, idx) => {
                const rowNumber = (currentPage - 1) * 15 + idx + 1;
                const isPending = item.status === "PENDING";
                const fileName = formatStudentDocumentDisplayName(
                  item.studentName,
                  "outline",
                );

                // SV chưa có bản ghi đề cương (chưa nộp, chưa phân công GVNX): không có lịch sử, không thao tác được
                const hasOutline = Boolean(item.publicId);
                const isMainSupervisor = item.canWriteAdvisorFeedback === true;
                const canReviewerAction =
                  activeRole === "reviewer" &&
                  item.canReview === true &&
                  isPending &&
                  deadlineInfo.canReview;
                // Đang gia hạn chấm: SV không sửa được nữa nên chỉ còn Đạt / Không đạt
                const isFinalDecision = deadlineInfo.status === "EXTENDED";
                const canSupervisorAction =
                  activeRole === "guide" &&
                  isMainSupervisor &&
                  deadlineInfo.canWriteFeedback;

                return (
                  // Bấm vào dòng để xem lịch sử các lần nộp đề cương
                  <tr
                    key={item.publicId || `topic-${item.topicPublicId}`}
                    data-id={item.publicId || undefined}
                    tabIndex={hasOutline ? 0 : undefined}
                    title={
                      hasOutline
                        ? `Bấm để xem lịch sử nộp đề cương của ${item.studentName}`
                        : undefined
                    }
                    onClick={hasOutline ? () => setHistoryItem(item) : undefined}
                    onKeyDown={(e) => {
                      if (!hasOutline || e.target !== e.currentTarget) return;
                      if (e.key === "Enter" || e.key === " ") {
                        e.preventDefault();
                        setHistoryItem(item);
                      }
                    }}
                    className={
                      hasOutline
                        ? "cursor-pointer transition-colors hover:bg-blue-50/40 focus-visible:bg-blue-50/40 focus-visible:outline-none"
                        : "transition-colors"
                    }
                  >
                    <td className="px-4 py-4 text-center text-[13px] font-semibold text-slate-400">
                      {rowNumber}
                    </td>

                    {/* SINH VIÊN */}
                    <td className="px-5 py-4">
                      <p
                        className="truncate text-[13.5px] font-bold text-slate-900"
                        title={item.studentName}
                      >
                        {item.studentName}
                      </p>
                      <p className="mt-0.5 truncate font-mono text-[12px] text-slate-500">
                        {item.studentCode}
                      </p>
                    </td>

                    {/* ĐỀ TÀI */}
                    <td className="max-w-[400px] px-5 py-4">
                      <p
                        className="line-clamp-2 text-[13px] font-medium leading-6 text-slate-800"
                        title={item.topicName || item.title || ""}
                      >
                        {item.topicName || item.title || (
                          <span className="italic text-slate-400">
                            Chưa có tên đề tài
                          </span>
                        )}
                      </p>
                    </td>

                    {/* FILE ĐỀ CƯƠNG & THỜI GIAN NỘP */}
                    <td className="py-4 pl-3 pr-5">
                      <div className="space-y-1.5">
                        {item.outlineFile ? (
                          <div>
                            <div
                              className="file-name-cell-wrap inline-flex items-center gap-1.5 whitespace-nowrap"
                              onClick={(e) => e.stopPropagation()}
                            >
                              <button
                                type="button"
                                onClick={() => handleDownloadOutline(item)}
                                className="font-bold text-[12px] text-blue-600 hover:text-blue-800 hover:underline leading-snug cursor-pointer text-left flex items-center gap-1"
                                title={`Bấm để tải xuống: ${fileName}`}
                              >
                                <Download className="w-3.5 h-3.5 shrink-0 text-blue-500" />
                                <span className="truncate max-w-[175px]">
                                  {fileName}
                                </span>
                              </button>
                            </div>
                            <div
                              className="mt-1 whitespace-nowrap font-mono text-[11px] text-slate-600"
                              title="Thời gian nộp"
                            >
                              {formatDate(item.submittedAt, "full")}
                            </div>
                          </div>
                        ) : !item.status ? (
                          <div className="text-[12.5px] text-slate-400 italic">
                            Chưa nộp đề cương
                          </div>
                        ) : (
                          <div className="text-[12.5px] text-amber-600">
                            Không có file
                          </div>
                        )}
                      </div>
                    </td>

                    {/* TRẠNG THÁI (ẩn ở tab Chưa nộp và Chờ duyệt) */}
                    {showStatusCol && (
                      <td className="px-5 py-4">
                        <span
                          className={`inline-flex items-center whitespace-nowrap rounded-full border px-3 py-1.5 text-[11.5px] font-bold ${getOutlineStatusBadgeClass(
                            item.status,
                          )}`}
                        >
                          {item.statusDescription ||
                            getOutlineStatusLabel(item.status)}
                        </span>
                        {item.reviewedAt && (
                          <div className="mt-1.5 whitespace-nowrap font-mono text-[11px] text-slate-500">
                            {formatDate(item.reviewedAt, "full")}
                          </div>
                        )}
                      </td>
                    )}

                    {/* THAO TÁC */}
                    {showActionCol && (
                      <td
                        className="whitespace-nowrap px-5 py-4"
                        onClick={(e) => e.stopPropagation()}
                      >
                          <div className="flex items-center justify-start gap-2">
                            {/* Thao tác cho GVNX (Thẩm định đề cương) */}
                            {activeRole === "reviewer" && (
                              <>
                                {isPending ? (
                                  canReviewerAction ? (
                                    <>
                                      <Button
                                        type="button"
                                        variant="success"
                                        size="sm"
                                        className="text-[12px] font-bold"
                                        onClick={() => handleClickApprove(item)}
                                        title="Phê duyệt đề cương"
                                      >
                                        Duyệt
                                      </Button>
                                      <Button
                                        type="button"
                                        variant="outline"
                                        size="sm"
                                        className="border-red-200 text-[12px] font-bold text-red-600 hover:bg-red-50 hover:text-red-700"
                                        onClick={() => handleClickReject(item)}
                                        title={
                                          isFinalDecision
                                            ? "Đánh giá Không đạt đề cương"
                                            : "Từ chối / Yêu cầu chỉnh sửa đề cương"
                                        }
                                      >
                                        Từ chối
                                      </Button>
                                    </>
                                  ) : (
                                    <div
                                      className="flex items-center gap-2"
                                      title={
                                        !deadlineInfo.canReview
                                          ? deadlineInfo.status === "CLOSED"
                                            ? "Đã hết hạn thẩm định đề cương"
                                            : deadlineInfo.label
                                          : "Chưa đủ điều kiện thẩm định"
                                      }
                                    >
                                      <Button
                                        type="button"
                                        variant="success"
                                        size="sm"
                                        className="text-[12px] font-bold"
                                        disabled
                                      >
                                        Duyệt
                                      </Button>
                                      <Button
                                        type="button"
                                        variant="outline"
                                        size="sm"
                                        className="border-red-200 text-[12px] font-bold text-red-600"
                                        disabled
                                      >
                                        Từ chối
                                      </Button>
                                    </div>
                                  )
                                ) : null}
                              </>
                            )}

                            {/* Thao tác cho GVHD (Gửi nhận xét góp ý) */}
                            {activeRole === "guide" && (
                              <>
                                {!hasOutline ? (
                                  <span className="text-[12px] text-slate-400">
                                    —
                                  </span>
                                ) : !isMainSupervisor ? (
                                  <span
                                    className="rounded-full bg-slate-100 px-3 py-1.5 text-[11.5px] font-bold text-slate-500"
                                    title="Giảng viên đồng hướng dẫn chỉ có quyền xem đề cương."
                                  >
                                    Đồng GVHD (Chỉ xem)
                                  </span>
                                ) : canSupervisorAction ? (
                                  <Button
                                    type="button"
                                    size="sm"
                                    className="gap-1 text-[12px] font-bold"
                                    onClick={() => setFeedbackItem(item)}
                                  >
                                    <MessageSquare className="w-3.5 h-3.5" />
                                    <span>
                                      {item.advisorFeedback ? "Sửa góp ý" : "Góp ý"}
                                    </span>
                                  </Button>
                                ) : (
                                  <span
                                    className="inline-flex"
                                    title={
                                      deadlineInfo.status === "CLOSED"
                                        ? "Đã khóa góp ý do hết hạn"
                                        : deadlineInfo.label
                                    }
                                  >
                                    <Button
                                      type="button"
                                      size="sm"
                                      className="gap-1 text-[12px] font-bold"
                                      disabled
                                    >
                                      <MessageSquare className="w-3.5 h-3.5" />
                                      <span>
                                        {item.advisorFeedback ? "Sửa góp ý" : "Góp ý"}
                                      </span>
                                    </Button>
                                  </span>
                                )}
                              </>
                            )}
                          </div>
                        </td>
                    )}
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      {/* 4. Footer Phân trang */}
      {filtered.length > 0 && (
        <div className="flex shrink-0 flex-col gap-3 border-t border-slate-200 bg-white px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
          <p className="text-[12.5px] text-slate-500" id="paginationInfo">
            Hiển thị{" "}
            <span className="font-semibold text-slate-800">
              {(currentPage - 1) * 15 + 1}–
              {Math.min(currentPage * 15, filtered.length)}
            </span>{" "}
            trên{" "}
            <span className="font-semibold text-slate-800">
              {filtered.length}
            </span>{" "}
            đề cương
          </p>

          <div
            className="flex items-center justify-end gap-2"
            id="paginationControls"
          >
            <Button
              type="button"
              variant="outline"
              size="icon"
              disabled={currentPage <= 1}
              onClick={() => handlePageChange(Math.max(1, currentPage - 1))}
              aria-label="Trang trước"
            >
              <ChevronLeft size={18} />
            </Button>
            <span
              className="flex h-9 min-w-9 items-center justify-center rounded-lg bg-[#1565C0] px-3 text-[12px] font-semibold text-white"
              title={`Trang ${currentPage} / ${totalPages}`}
            >
              {currentPage}
            </span>
            <Button
              type="button"
              variant="outline"
              size="icon"
              disabled={currentPage >= totalPages}
              onClick={() =>
                handlePageChange(Math.min(totalPages, currentPage + 1))
              }
              aria-label="Trang sau"
            >
              <ChevronRight size={18} />
            </Button>
          </div>
        </div>
      )}
      </div>

      {/* Modals Popup */}
      <OutlineClassroomPreviewModal
        key={`preview-${previewItem?.publicId ?? "closed"}`}
        item={previewItem}
        isAlreadyRead={
          previewItem ? readOutlineIds.includes(previewItem.publicId) : false
        }
        onUnlockRead={handleUnlockRead}
        onClose={() => setPreviewItem(null)}
      />

      <ApproveOutlineModal
        key={`approve-${approveItem?.publicId ?? "closed"}`}
        item={approveItem}
        onClose={() => setApproveItem(null)}
        onConfirm={handleConfirmApprove}
        isPending={isReviewing}
      />

      <RejectOutlineModal
        key={`reject-${rejectItem?.publicId ?? "closed"}`}
        item={rejectItem}
        isFinalDecision={deadlineInfo.status === "EXTENDED"}
        onClose={() => setRejectItem(null)}
        onConfirm={handleConfirmReject}
        isPending={isReviewing}
      />

      <OutlineFeedbackModal
        key={`feedback-${feedbackItem?.publicId ?? "closed"}`}
        item={feedbackItem}
        initialValue={feedbackItem?.advisorFeedback || ""}
        onClose={() => setFeedbackItem(null)}
        onSave={handleSaveFeedback}
        isPending={isSubmittingFeedback}
      />

      <OutlineHistoryModal
        key={`history-${historyItem?.publicId ?? "closed"}`}
        item={historyItem}
        showAdvisorInfo={activeRole === "reviewer"}
        onClose={() => setHistoryItem(null)}
        onPreviewFile={(target) => setPreviewItem(target)}
      />
    </div>
  );
}
