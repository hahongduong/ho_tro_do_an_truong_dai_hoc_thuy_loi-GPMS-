import { useRef } from 'react'
import {
  Clock,
  Eye,
  Inbox,
  Search,
} from 'lucide-react'
import { Button, Input, Select, Skeleton } from '@/shared/components/ui'
import { formatDate, parseDate } from '@/shared/utils'
import {
  ApproveTopicModal,
  RejectTopicModal,
  TopicTitleHistoryModal,
} from '../components/TopicProposalModals'
import { useTopicProposals } from '../hooks/useTopicProposals'
import type {
  TopicDeadlineInfo,
  TopicProposalTabStatus,
  TopicTitleHistoryResponse,
} from '../types/topicProposal.types'

function getRemainingTime(endDate: string): string {
  const end = parseDate(endDate)
  if (!end) return 'Không xác định thời hạn'

  const diff = end.getTime() - Date.now()
  if (diff <= 0) return 'Đã hết hạn'

  const totalHours = Math.floor(diff / (1000 * 60 * 60))
  if (totalHours < 24) {
    return `Còn ${Math.max(1, totalHours)} giờ`
  }

  const totalDays = Math.ceil(diff / (1000 * 60 * 60 * 24))
  return `Còn ${totalDays} ngày`
}

// Phần trạng thái hiển thị sau dấu gạch đứng của nhãn "Hạn duyệt đề tài"
function getTopicDeadlineStatusText(deadline: TopicDeadlineInfo): string {
  switch (deadline.status) {
    case 'NOT_STARTED':
      return deadline.startDate
        ? `Mở từ ${formatDate(deadline.startDate, 'short')}`
        : 'Chưa đến thời gian duyệt'
    case 'OPEN':
      return deadline.endDate ? getRemainingTime(deadline.endDate) : 'Đang mở'
    case 'EXTENDED':
      return 'Đang gia hạn chấm'
    case 'CLOSED':
      return 'Đã hết hạn'
    default:
      return 'Chưa có'
  }
}

export default function TopicProposalsPage() {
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
    isLoading,
    tabStatus,
    setTabStatus,
    searchQuery,
    setSearchQuery,
    currentPage,
    setCurrentPage,
    totalPages,
    counts,
    filtered,
    pageData,
    approveTarget,
    setApproveTarget,
    isApproving,
    rejectTarget,
    setRejectTarget,
    isRejecting,
    historyTarget,
    setHistoryTarget,
    handleConfirmApprove,
    handleConfirmReject,
  } = useTopicProposals()

  const scrollContainerRef = useRef<HTMLDivElement>(null)

  return (
    <div
      className="h-full flex flex-col min-h-0 bg-white border border-slate-200/90 rounded-2xl shadow-xs overflow-hidden select-none"
      style={{
        fontFamily:
          '"Inter", system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
      }}
    >
      {/* 1. HEADER: HỌC KỲ, THỜI HẠN, TABS VÀ TÌM KIẾM */}
      <div className="px-4 pt-4 pb-3 sm:px-5 border-b border-slate-100 flex flex-col gap-3 shrink-0 bg-white">
        {/* Hàng trên: Bộ chọn năm học, học kỳ & hạn duyệt đề tài (giống trang duyệt GVHD) */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2 shrink-0">
            <Select
              aria-label="Chọn năm học"
              containerClassName="w-[140px]"
              value={selectedSemester?.academicYear ?? ''}
              onChange={(e) => handleAcademicYearChange(e.target.value)}
              disabled={semestersLoading || academicYears.length === 0}
              className="h-10 border-slate-200 text-sm font-semibold text-slate-800"
            >
              {academicYears.length === 0 ? (
                <option value="">Chưa có năm học</option>
              ) : (
                academicYears.map((year) => (
                  <option key={year} value={year}>
                    {year.replace('-', '–')}
                  </option>
                ))
              )}
            </Select>

            <Select
              aria-label="Chọn học kỳ"
              containerClassName="w-[140px]"
              value={selectedSemesterId}
              onChange={(e) => {
                setSelectedSemesterId(e.target.value)
                setCurrentPage(1)
              }}
              disabled={
                semestersLoading ||
                (termsOfYear.length === 0 && semesters.length === 0)
              }
              className="h-10 border-slate-200 text-sm font-semibold text-slate-800"
            >
              {(selectedSemester?.academicYear ? termsOfYear : semesters).map(
                (sem) => (
                  <option key={sem.publicId} value={sem.publicId}>
                    {sem.term || sem.name}
                  </option>
                ),
              )}
            </Select>
          </div>

          {/* Hạn duyệt đề tài lấy động từ BE (SV_CHINH_SUA_NOP_LAI_DE_CUONG) */}
          <div
            className={`flex min-h-10 shrink-0 flex-wrap items-center gap-2 rounded-lg border px-3 py-2 text-[12px] font-semibold ${
              deadlineInfo.status === 'CLOSED'
                ? 'border-red-200 bg-red-50 text-red-700'
                : 'border-amber-200 bg-amber-50 text-amber-800'
            }`}
          >
            <Clock size={16} />

            {deadlineLoading ? (
              <Skeleton className="h-4 w-32 bg-amber-200/70" />
            ) : !deadlineInfo.endDate || deadlineInfo.status === 'NOT_CONFIGURED' ? (
              <span>Hạn duyệt đề tài: Chưa có</span>
            ) : (
              <>
                <span>
                  Hạn duyệt đề tài:{' '}
                  <span className="font-bold">
                    {formatDate(deadlineInfo.endDate, 'short')}
                  </span>
                </span>
                <span
                  className={`h-4 w-px ${
                    deadlineInfo.status === 'CLOSED' ? 'bg-red-200' : 'bg-amber-300'
                  }`}
                />
                <span>{getTopicDeadlineStatusText(deadlineInfo)}</span>
              </>
            )}
          </div>
        </div>

        {/* Hàng dưới: Tabs trạng thái và Ô tìm kiếm */}
        <div className="flex flex-col md:flex-row items-stretch md:items-center justify-between gap-3.5">
          <div className="inline-flex min-w-max shrink-0 items-center gap-1.5 overflow-x-auto rounded-xl border border-slate-200/80 bg-slate-100/90 p-1">
            {(
              [
                { key: 'PENDING', label: 'Chưa duyệt', count: counts.pending },
                { key: 'APPROVED', label: 'Đã duyệt', count: counts.approved },
                { key: 'REJECTED', label: 'Đã từ chối', count: counts.rejected },
                { key: '', label: 'Tất cả', count: counts.all },
              ] as const
            ).map((tab) => {
              const active = tabStatus === tab.key
              return (
                <button
                  key={tab.key}
                  type="button"
                  onClick={() => {
                    setTabStatus(tab.key as TopicProposalTabStatus)
                    setCurrentPage(1)
                  }}
                  className={`flex shrink-0 cursor-pointer items-center gap-2 whitespace-nowrap rounded-lg px-4 py-2 text-[13px] transition-all ${
                    active
                      ? 'bg-blue-600 font-bold text-white shadow-sm'
                      : 'font-medium text-slate-700 hover:bg-white hover:text-blue-700'
                  }`}
                >
                  <span>{tab.label}</span>
                  <span
                    className={`rounded-full px-2 py-0.5 text-[11px] ${
                      active
                        ? 'bg-white font-bold text-blue-700'
                        : tab.key === 'PENDING' && tab.count > 0
                          ? 'bg-amber-100 font-semibold text-amber-800'
                          : 'bg-slate-200/80 font-semibold text-slate-700'
                    }`}
                  >
                    {tab.count}
                  </span>
                </button>
              )
            })}
          </div>

          <div className="relative min-w-[200px] flex-1">
            <Search
              size={18}
              className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400"
            />
            <Input
              type="text"
              aria-label="Tìm kiếm đề tài"
              value={searchQuery}
              onChange={(e) => {
                setSearchQuery(e.target.value)
                setCurrentPage(1)
              }}
              placeholder="Tìm theo tên SV, MSSV, tên đề tài..."
              className="h-10 bg-slate-50 pl-10 pr-4 text-[13px] text-slate-700 placeholder:text-[13px] focus-visible:bg-white"
            />
          </div>
        </div>
      </div>

      {/* 2. BẢNG DANH SÁCH */}
      <div
        ref={scrollContainerRef}
        className="flex-1 min-h-0 overflow-y-auto overflow-x-auto scrollbar-thin scrollbar-thumb-slate-200"
      >
        {isLoading ? (
          <div className="p-6 space-y-3">
            {[1, 2, 3, 4, 5].map((i) => (
              <div key={i} className="h-14 bg-slate-50 rounded-xl animate-pulse" />
            ))}
          </div>
        ) : filtered.length === 0 ? (
          <div className="h-full flex flex-col items-center justify-center py-16 px-4 text-center">
            <div className="w-14 h-14 rounded-2xl bg-slate-100 flex items-center justify-center text-slate-400 mb-3">
              <Inbox size={28} />
            </div>
            <p className="text-[13px] font-semibold text-slate-700">
              Không có yêu cầu tên đề tài nào
            </p>
            <p className="mt-1 text-[13px] text-slate-400">
              Thử thay đổi bộ lọc trạng thái hoặc từ khóa tìm kiếm.
            </p>
          </div>
        ) : (
          <table className="w-full min-w-[1150px] border-collapse text-left">
            <thead className="sticky top-0 z-10 bg-slate-50">
              <tr className="border-b border-slate-200 text-[11.5px] font-bold uppercase tracking-wider whitespace-nowrap text-slate-500">
                <th className="w-16 px-5 py-4 text-center">STT</th>
                <th className="w-[180px] px-5 py-4">Sinh viên</th>
                <th className="w-[160px] px-5 py-4">Phân loại</th>
                <th className="min-w-[280px] px-5 py-4">Tên đề tài</th>
                <th className="w-[150px] py-4 pl-5 pr-2">Thời gian gửi</th>
                <th className="w-[130px] py-4 pl-2 pr-5 text-center">Trạng thái</th>
                <th className="w-[180px] px-5 py-4 text-center">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {pageData.map((item: TopicTitleHistoryResponse, idx) => {
                const globalIndex = (currentPage - 1) * 15 + idx + 1
                const isInitial = item.oldName === null
                const isPending = item.status === 'PENDING'
                const isApproved = item.status === 'APPROVED'
                const isRejected = item.status === 'REJECTED'

                const isMainSupervisor = item.canReview === true
                const canReviewByDeadline = deadlineInfo.canTeacherReview === true
                const canAction = isPending && isMainSupervisor && canReviewByDeadline

                let disabledTooltip = ''
                if (!isMainSupervisor) {
                  disabledTooltip = 'Chỉ giảng viên hướng dẫn chính mới có quyền duyệt tên đề tài.'
                } else if (!canReviewByDeadline) {
                  disabledTooltip =
                    deadlineInfo.status === 'CLOSED'
                      ? 'Đã quá thời hạn duyệt tên đề tài. Vui lòng liên hệ Trưởng bộ môn để được gia hạn chấm.'
                      : 'Chưa tới thời hạn duyệt tên đề tài.'
                }

                return (
                  // Bấm vào dòng để xem lịch sử thay đổi tên đề tài
                  <tr
                    key={item.publicId}
                    tabIndex={0}
                    title="Bấm để xem lịch sử thay đổi tên đề tài"
                    onClick={() => setHistoryTarget(item)}
                    onKeyDown={(e) => {
                      if (e.target !== e.currentTarget) return
                      if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault()
                        setHistoryTarget(item)
                      }
                    }}
                    className="cursor-pointer transition-colors hover:bg-blue-50/40 focus-visible:bg-blue-50/40 focus-visible:outline-none"
                  >
                    <td className="px-5 py-4 text-center text-[13px] font-semibold text-slate-400">
                      {globalIndex}
                    </td>

                    <td className="px-5 py-4">
                      <p className="text-[13.5px] font-bold text-slate-900">
                        {item.studentName}
                      </p>
                      <p className="mt-0.5 font-mono text-[12px] text-slate-500">
                        {item.studentCode}
                      </p>
                    </td>

                    {/* Phân loại đơn: Chốt tên lần đầu vs Xin đổi tên */}
                    <td className="px-5 py-4">
                      {isInitial ? (
                        <span className="inline-flex items-center whitespace-nowrap rounded-full border border-blue-200/80 bg-blue-50 px-2.5 py-1 text-[11.5px] font-bold text-blue-700">
                          Chốt tên lần đầu
                        </span>
                      ) : (
                        <span className="inline-flex items-center whitespace-nowrap rounded-full border border-purple-200/80 bg-purple-50 px-2.5 py-1 text-[11.5px] font-bold text-purple-700">
                          Xin đổi tên đề tài
                        </span>
                      )}
                    </td>

                    {/* Nội dung đề tài: Tên mới + Tên cũ */}
                    <td className="max-w-[400px] px-5 py-4">
                      <p
                        className="line-clamp-2 text-[13px] font-medium leading-6 text-slate-800"
                        title={item.newName}
                      >
                        {item.newName}
                      </p>
                      <p
                        className="mt-0.5 line-clamp-1 text-[12px] text-slate-500"
                        title={item.oldName || 'Chưa có'}
                      >
                        <span className="text-slate-400">Tên cũ:</span>{' '}
                        {item.oldName ? (
                          <span className="text-slate-600">{item.oldName}</span>
                        ) : (
                          <span className="italic text-slate-400">
                            Chưa có (Chốt lần đầu)
                          </span>
                        )}
                      </p>
                    </td>

                    {/* Thời gian gửi đơn */}
                    <td className="whitespace-nowrap py-4 pl-5 pr-2 text-[12.5px] font-normal text-slate-600">
                      {formatDate(item.requestedAt, 'full')}
                    </td>

                    {/* Trạng thái đơn */}
                    <td className="whitespace-nowrap py-4 pl-2 pr-5 text-center">
                      {isApproved && (
                        <div className="inline-flex flex-col items-center gap-1">
                          <span className="rounded-full bg-emerald-100 px-3 py-1.5 text-[11.5px] font-bold text-emerald-700">
                            Đã duyệt
                          </span>
                        </div>
                      )}
                      {isRejected && (
                        <div className="inline-flex flex-col items-center gap-1">
                          <span className="rounded-full bg-red-100 px-3 py-1.5 text-[11.5px] font-bold text-red-700">
                            Đã từ chối
                          </span>
                        </div>
                      )}
                      {isPending && (
                        <span className="rounded-full bg-amber-100 px-3 py-1.5 text-[11.5px] font-bold text-amber-700">
                          Chờ duyệt
                        </span>
                      )}
                    </td>

                    {/* Thao tác — chặn click lan lên dòng để không mở lịch sử */}
                    <td
                      className="whitespace-nowrap px-5 py-4"
                      onClick={(e) => e.stopPropagation()}
                    >
                      <div className="flex items-center justify-center gap-2">
                        {isPending &&
                          (!isMainSupervisor ? (
                            <span
                              className="rounded-md border border-slate-200 bg-slate-100 px-2.5 py-1 text-[11.5px] font-semibold text-slate-500"
                              title="Bạn là GVHD đồng hướng dẫn, chỉ có quyền xem."
                            >
                              Đồng hướng dẫn (Chỉ xem)
                            </span>
                          ) : canAction ? (
                            <>
                              <Button
                                type="button"
                                variant="success"
                                size="sm"
                                className="text-[12px] font-bold"
                                onClick={() => setApproveTarget(item)}
                              >
                                Duyệt
                              </Button>
                              <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                className="border-red-200 text-[12px] font-bold text-red-600 hover:bg-red-50 hover:text-red-700"
                                onClick={() => setRejectTarget(item)}
                              >
                                Từ chối
                              </Button>
                            </>
                          ) : (
                            <div
                              className="flex items-center gap-2"
                              title={disabledTooltip}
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
                          ))}

                        {/* Đơn đã xử lý: icon con mắt để xem lịch sử */}
                        {(isApproved || isRejected) && (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon"
                            className="h-8 w-8 text-slate-500 hover:text-blue-600"
                            aria-label={`Xem lịch sử đề tài của ${item.studentName}`}
                            title="Xem lịch sử"
                            onClick={() => setHistoryTarget(item)}
                          >
                            <Eye className="h-4 w-4" />
                          </Button>
                        )}
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        )}
      </div>

      {/* 3. FOOTER PHÂN TRANG */}
      {filtered.length > 0 && (
        <div className="p-3.5 sm:px-5 border-t border-slate-100 flex flex-col sm:flex-row items-center justify-between gap-3 text-[12.5px] text-slate-500 shrink-0 bg-white">
          <div>
            Hiển thị{' '}
            <span className="font-semibold text-slate-800">
              {filtered.length === 0 ? 0 : (currentPage - 1) * 15 + 1}
            </span>{' '}
            -{' '}
            <span className="font-semibold text-slate-800">
              {Math.min(currentPage * 15, filtered.length)}
            </span>{' '}
            trong tổng số{' '}
            <span className="font-semibold text-slate-800">{filtered.length}</span> đơn
          </div>

          <div className="flex items-center gap-1.5">
            <button
              type="button"
              disabled={currentPage <= 1}
              onClick={() => {
                setCurrentPage((p) => Math.max(1, p - 1))
                scrollContainerRef.current?.scrollTo({ top: 0, behavior: 'smooth' })
              }}
              className="px-3 py-1.5 rounded-lg border border-slate-200 text-[12px] font-bold hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed transition cursor-pointer"
            >
              Trước
            </button>
            <span className="px-3 py-1 text-[12px] font-bold text-slate-700">
              {currentPage} / {totalPages}
            </span>
            <button
              type="button"
              disabled={currentPage >= totalPages}
              onClick={() => {
                setCurrentPage((p) => Math.min(totalPages, p + 1))
                scrollContainerRef.current?.scrollTo({ top: 0, behavior: 'smooth' })
              }}
              className="px-3 py-1.5 rounded-lg border border-slate-200 text-[12px] font-bold hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed transition cursor-pointer"
            >
              Sau
            </button>
          </div>
        </div>
      )}

      {/* Modals Popup */}
      <ApproveTopicModal
        item={approveTarget}
        onClose={() => setApproveTarget(null)}
        onConfirm={handleConfirmApprove}
        isPending={isApproving}
      />
      <RejectTopicModal
        item={rejectTarget}
        onClose={() => setRejectTarget(null)}
        onConfirm={handleConfirmReject}
        isPending={isRejecting}
      />
      <TopicTitleHistoryModal
        item={historyTarget}
        onClose={() => setHistoryTarget(null)}
      />
    </div>
  )
}
