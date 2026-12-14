import { useMemo, useState } from 'react'
import { AlertTriangle, CheckCircle2, FileDown, FileSpreadsheet, Info, Lock, Send } from 'lucide-react'
import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogTitle,
  Skeleton,
  Textarea,
} from '@/shared/components/ui'
import { isApiError } from '@/shared/types'
import { cn } from '@/shared/utils/cn'
import { RubricScoreTable } from '@/features/lecturer/defense_management'
import { useAdvisorGradeSheet, useSaveAdvisorGradeDraft, useSubmitAdvisorGradeSheet } from '../hooks/useAdvisorGrade'
import type { AdvisorGradeSheet, AdvisorGradeTopic } from '../types/advisorGrade.types'
import {
  canOpenAdvisorGradeSheet,
  computeAdvisorGradePreview,
  formatAdvisorGradeDateTime,
  getAdvisorGradeReadonlyMessage,
  getInitialScoreInputs,
  getSheetLockAt,
  getSubmitBlockers,
  isAdvisorGradeAlreadySubmittedError,
  isAdvisorGradeLockingError,
  isBelowAdvisorPassScore,
  parseScoreInput,
  toAdvisorGradeSheetBody,
  type AdvisorGradeScores,
} from '../utils/advisorGrade.utils'

// Popup phiếu chấm điểm hướng dẫn: mở phiếu (C2/C3), lưu nháp (C4), nộp / nộp lại phiếu (C5).
// Phiếu đã nộp vẫn sửa được (nộp lại) cho đến khi qua endDate mốc Tổ chức hội đồng bảo vệ của ngành SV.
// Lỗi C4/C5 hiện ngay trong popup (request có skipErrorToast), không dùng toast.error.

interface AdvisorGradingDialogProps {
  /** Dòng C1 đang mở; `null` = popup đóng */
  topic: AdvisorGradeTopic | null
  onClose: () => void
}

export function AdvisorGradingDialog({ topic, onClose }: AdvisorGradingDialogProps) {
  if (!topic || !canOpenAdvisorGradeSheet(topic)) return null
  // key: đổi đề tài → làm mới toàn bộ state của popup
  return <AdvisorGradingDialogBody key={topic.topicPublicId} topic={topic} onClose={onClose} />
}

interface Notice {
  tone: 'error' | 'success'
  text: string
}

const SCORE_INPUT_ERROR = 'Điểm phải là số từ 0 đến 10, tối đa 1 chữ số thập phân'

function AdvisorGradingDialogBody({ topic, onClose }: AdvisorGradingDialogProps & { topic: AdvisorGradeTopic }) {
  const sheetQuery = useAdvisorGradeSheet({
    topicPublicId: topic.topicPublicId,
    sheetPublicId: topic.sheetPublicId,
  })
  const saveDraft = useSaveAdvisorGradeDraft()
  const submitSheet = useSubmitAdvisorGradeSheet()
  const sheet = sheetQuery.data

  // ---- State của form ----
  const [inputs, setInputs] = useState<Record<string, string>>({})
  const [comment, setComment] = useState('')
  const [dirty, setDirty] = useState(false)
  const [submitAttempted, setSubmitAttempted] = useState(false)
  const [confirmSubmit, setConfirmSubmit] = useState(false)
  const [confirmClose, setConfirmClose] = useState(false)
  const [notice, setNotice] = useState<Notice | null>(null)

  // Nạp lại form khi có phiếu mới / phiếu đổi quyền sửa (vừa bị khóa → chỉ xem).
  // Không đưa `status` vào key: lưu nháp, nộp, nộp lại hay gặp 3118 (phiếu đã nộp ở tab khác)
  // đều còn sửa được → giữ nguyên những gì đang nhập.
  const formKey = sheet ? `${sheet.sheetPublicId}:${sheet.canEdit}` : null
  const [loadedKey, setLoadedKey] = useState<string | null>(null)
  if (sheet && formKey !== loadedKey) {
    setLoadedKey(formKey)
    setInputs(getInitialScoreInputs(sheet))
    setComment(sheet.generalComment ?? '')
    setDirty(false)
    setSubmitAttempted(false)
    setConfirmSubmit(false)
    setConfirmClose(false)
  }

  const groups = useMemo(() => sheet?.groups ?? [], [sheet])
  const rubricGroups = useMemo(
    () =>
      groups.map((g) => ({
        id: g.publicId,
        name: g.name,
        criteria: g.criteria.map((c) => ({ id: c.publicId, name: c.name, weight: c.weight })),
      })),
    [groups],
  )

  const { scores, invalidIds, invalidMessages } = useMemo(() => {
    const result: AdvisorGradeScores = {}
    const invalid = new Set<string>()
    // Câu lỗi riêng của từng ô (vd "Điểm không được nhập chữ cái")
    const messages: Record<string, string> = {}
    for (const group of groups) {
      for (const criteria of group.criteria) {
        const parsed = parseScoreInput(inputs[criteria.publicId])
        if (parsed.ok) result[criteria.publicId] = parsed.value
        else {
          result[criteria.publicId] = null
          invalid.add(criteria.publicId)
          messages[criteria.publicId] = parsed.error
        }
      }
    }
    return { scores: result, invalidIds: invalid, invalidMessages: messages }
  }, [groups, inputs])

  const preview = useMemo(() => computeAdvisorGradePreview(groups, scores), [groups, scores])
  const blockers = useMemo(() => getSubmitBlockers(groups, scores, comment), [groups, scores, comment])
  const missingIds = useMemo(() => new Set(blockers.missingCriteriaIds), [blockers])

  const canEdit = sheet?.canEdit === true
  // Lỗi từng ô điểm: sai định dạng, hoặc bấm Nộp khi còn ô trống
  const scoreErrors = useMemo(() => {
    const result: Record<string, string> = {}
    invalidIds.forEach((id) => {
      result[id] = invalidMessages[id] ?? SCORE_INPUT_ERROR
    })
    if (submitAttempted) {
      missingIds.forEach((id) => {
        if (!result[id]) result[id] = 'Chưa nhập điểm'
      })
    }
    return result
  }, [invalidIds, invalidMessages, missingIds, submitAttempted])
  const isBusy = saveDraft.isPending || submitSheet.isPending

  // ---- Xử lý ----
  function requestClose() {
    if (isBusy) return
    if (canEdit && dirty) {
      setConfirmClose(true)
      return
    }
    onClose()
  }

  function handleMutationError(error: unknown) {
    const message = isApiError(error) ? error.message : 'Không lưu được phiếu chấm. Vui lòng thử lại.'
    let text = message
    if (isAdvisorGradeLockingError(error)) text = `${message} Phiếu đã chuyển sang chế độ chỉ xem.`
    else if (isAdvisorGradeAlreadySubmittedError(error)) {
      text = `${message} Điểm bạn đang nhập vẫn được giữ, bấm "Nộp lại" để cập nhật.`
    }
    setNotice({ tone: 'error', text })
  }

  function buildVariables(current: AdvisorGradeSheet) {
    return {
      topicPublicId: topic.topicPublicId,
      sheetPublicId: current.sheetPublicId,
      body: toAdvisorGradeSheetBody(groups, scores, comment),
    }
  }

  function handleSaveDraft() {
    if (!sheet) return
    if (invalidIds.size > 0) {
      setNotice({ tone: 'error', text: 'Có điểm chưa hợp lệ, vui lòng sửa trước khi lưu.' })
      return
    }
    setNotice(null)
    saveDraft.mutate(buildVariables(sheet), {
      onSuccess: () => {
        setDirty(false)
        // Không hiện thêm thông báo trong popup: hook đã hiện toast "Đã lưu nháp phiếu chấm"
      },
      onError: handleMutationError,
    })
  }

  function handleSubmitClick() {
    setSubmitAttempted(true)
    setNotice(null)
    if (invalidIds.size > 0 || blockers.missingCriteriaIds.length > 0 || blockers.missingComment) return
    setConfirmSubmit(true)
  }

  function handleConfirmSubmit() {
    if (!sheet) return
    submitSheet.mutate(buildVariables(sheet), {
      onSuccess: () => {
        setDirty(false)
        setSubmitAttempted(false)
        setConfirmSubmit(false)
        // Không hiện thêm thông báo trong popup: hook đã hiện toast "Đã nộp phiếu chấm" / "Đã cập nhật điểm hướng dẫn"
      },
      onError: (error) => {
        setConfirmSubmit(false)
        handleMutationError(error)
      },
    })
  }

  function handleScoreChange(criteriaId: string, value: string) {
    setInputs((prev) => ({ ...prev, [criteriaId]: value }))
    setDirty(true)
    setConfirmSubmit(false)
  }

  // ---- Hiển thị ----
  const lockAt = getSheetLockAt(sheet?.deadline) ?? topic.lockAt
  const readonlyMessage = sheet && !sheet.canEdit ? getAdvisorGradeReadonlyMessage(sheet.readonlyReason, lockAt) : null
  const isSubmitted = sheet?.status === 'SUBMITTED'
  // Phiếu đã nộp và chưa sửa gì → điểm chính thức BE trả; đang sửa để nộp lại → điểm tạm tính
  const showOfficialScore = isSubmitted && !dirty
  const headerScore = showOfficialScore ? sheet?.advisorScore ?? null : preview.advisorScore
  // Đang chấm, đã nhập đủ tiêu chí mà điểm dưới ngưỡng đạt → cảnh báo SV sẽ trượt, không được phản biện
  const passScore = sheet?.passScore
  const belowPassScore =
    canEdit &&
    preview.totalCriteria > 0 &&
    preview.gradedCount === preview.totalCriteria &&
    isBelowAdvisorPassScore(preview.advisorScore, passScore)
  const belowPassMessage = `Điểm hướng dẫn dưới ${passScore ?? 5.5}: khi nộp, sinh viên sẽ bị trượt đồ án, không được tham gia phản biện và bạn không thể sửa lại điểm.`
  const studentName = sheet?.student?.fullName ?? topic.studentName
  const studentCode = sheet?.student?.studentCode ?? topic.studentCode

  return (
    <Dialog open onOpenChange={(open) => !open && requestClose()}>
      <DialogContent className="flex max-h-[92vh] w-full max-w-[960px] flex-col gap-0 overflow-hidden rounded-2xl p-0">
        {/* Header */}
        <div className="flex shrink-0 items-center justify-between gap-4 border-b border-slate-100 py-4 pl-7 pr-14">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-blue-100/80 bg-blue-50 text-[#1565C0]">
              <FileSpreadsheet className="h-4 w-4" />
            </div>
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <DialogTitle className="text-[15px] font-bold text-slate-800">
                  Phiếu chấm hướng dẫn: <span className="text-[#1565C0]">{studentName ?? '—'}</span>
                </DialogTitle>
                {studentCode && (
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-semibold text-slate-500">
                    MSV: {studentCode}
                  </span>
                )}
              </div>
              <DialogDescription className="mt-0.5 max-w-[620px] truncate text-[12px]" title={topic.topicName}>
                Đề tài: {topic.topicName}
              </DialogDescription>
            </div>
          </div>
          <div className="flex shrink-0 flex-col items-end">
            <div className="flex items-baseline gap-1 rounded-xl bg-[#0D47A1] px-3.5 py-1.5 text-white shadow-xs">
              <span className="text-[17px] font-extrabold leading-none tracking-tight" data-testid="advisor-grade-score">
                {headerScore === null ? '—' : headerScore.toFixed(1)}
              </span>
              <span className="text-[11.5px] font-semibold text-blue-200">/10.0</span>
            </div>
            <span className="mt-1 text-[11px] text-slate-400">{showOfficialScore ? 'Điểm chính thức' : 'Điểm tạm tính'}</span>
          </div>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto px-7 py-4">
          {sheetQuery.isPending ? (
            <div className="space-y-2" aria-label="Đang tải phiếu chấm">
              {Array.from({ length: 6 }, (_, i) => (
                <Skeleton key={i} className="h-9 w-full" />
              ))}
            </div>
          ) : sheetQuery.isError || !sheet ? (
            <div className="flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-[13px] text-[#DC2626]">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>
                Không mở được phiếu chấm.
                {isApiError(sheetQuery.error) && ` ${sheetQuery.error.message}`}
              </span>
            </div>
          ) : (
            <>
              {readonlyMessage && (
                <div className="mb-3 flex items-start gap-2 rounded-lg border border-slate-200 bg-slate-50 px-4 py-2.5 text-[12.5px] text-slate-600">
                  <Lock className="mt-0.5 h-4 w-4 shrink-0 text-slate-400" />
                  <span>
                    {readonlyMessage}
                    {isSubmitted && sheet.submittedAt && ` Nộp lúc ${formatAdvisorGradeDateTime(sheet.submittedAt)}.`}
                  </span>
                </div>
              )}
              {canEdit && (
                <div className="mb-3 flex items-start gap-2 text-[12px] text-slate-500">
                  <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-slate-400" />
                  <span>
                    {isSubmitted
                      ? `Phiếu đã nộp${sheet.submittedAt ? ` lúc ${formatAdvisorGradeDateTime(sheet.submittedAt)}` : ''}${
                          sheet.advisorScore === null ? '' : `, điểm chính thức ${sheet.advisorScore.toFixed(1)}`
                        }. Sửa điểm rồi bấm "Nộp lại" để cập nhật.`
                      : 'Điểm chỉ được ghi nhận khi nộp phiếu.'}
                    {lockAt && ` Sửa được đến ${formatAdvisorGradeDateTime(lockAt)}.`}
                  </span>
                </div>
              )}

              <RubricScoreTable
                groups={rubricGroups}
                values={inputs}
                onChange={handleScoreChange}
                disabled={!canEdit || isBusy}
                errors={scoreErrors}
                total={headerScore}
                textInput
              />

              {belowPassScore && (
                <div
                  role="alert"
                  className="mt-3 flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2.5 text-[12.5px] font-semibold text-[#DC2626]"
                >
                  <AlertTriangle className="mt-0.5 size-4 shrink-0" />
                  <span>{belowPassMessage}</span>
                </div>
              )}

              <div className="mt-4">
                <label htmlFor="advisor-grade-comment" className="mb-1.5 block text-[13px] font-semibold text-slate-700">
                  Nhận xét chung {canEdit && <span className="text-[#DC2626]">*</span>}
                </label>
                <Textarea
                  id="advisor-grade-comment"
                  value={comment}
                  disabled={!canEdit || isBusy}
                  aria-invalid={submitAttempted && blockers.missingComment}
                  placeholder={canEdit ? 'Nhận xét về quá trình thực hiện đồ án của sinh viên (bắt buộc khi nộp)' : 'Chưa có nhận xét'}
                  onChange={(e) => {
                    setComment(e.target.value)
                    setDirty(true)
                    setConfirmSubmit(false)
                  }}
                  className="min-h-[90px] text-[13px]"
                />
                {submitAttempted && blockers.missingComment && (
                  <p className="mt-1 text-[12px] font-semibold text-[#DC2626]">Vui lòng nhập nhận xét chung trước khi nộp</p>
                )}
              </div>

              {submitAttempted && blockers.missingCriteriaIds.length > 0 && (
                <p className="mt-3 text-[12.5px] font-semibold text-[#DC2626]">
                  Còn {blockers.missingCriteriaIds.length} tiêu chí chưa có điểm, cần chấm đủ trước khi nộp.
                </p>
              )}
            </>
          )}

          {notice && (
            <div
              role={notice.tone === 'error' ? 'alert' : 'status'}
              className={cn(
                'mt-3 flex items-start gap-2 rounded-lg border px-4 py-2.5 text-[12.5px]',
                notice.tone === 'error'
                  ? 'border-red-200 bg-red-50 text-[#DC2626]'
                  : 'border-emerald-200 bg-emerald-50 text-emerald-700',
              )}
            >
              {notice.tone === 'error' ? (
                <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
              ) : (
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              )}
              <span>{notice.text}</span>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="flex shrink-0 flex-wrap items-center justify-end gap-3 border-t border-slate-100 bg-slate-50/70 px-7 py-3.5">
          {confirmClose ? (
            <>
              <span className="mr-auto text-[12.5px] font-semibold text-amber-700">
                Có thay đổi chưa lưu. Đóng sẽ mất các thay đổi này.
              </span>
              <Button variant="outline" onClick={() => setConfirmClose(false)}>
                Ở lại
              </Button>
              <Button variant="destructive" onClick={onClose}>
                Đóng không lưu
              </Button>
            </>
          ) : confirmSubmit && canEdit ? (
            <>
              <span className="mr-auto text-[12.5px] font-semibold text-amber-700">
                {isSubmitted ? 'Nộp lại sẽ thay điểm hướng dẫn đã nộp.' : 'Nộp phiếu sẽ ghi nhận điểm hướng dẫn.'}
                {belowPassScore ? (
                  <span className="text-[#DC2626]"> {belowPassMessage}</span>
                ) : (
                  lockAt && ` Bạn vẫn sửa được đến ${formatAdvisorGradeDateTime(lockAt)}.`
                )}{' '}
                Xác nhận{' '}
                {isSubmitted ? 'nộp lại' : 'nộp'}?
              </span>
              <Button variant="outline" disabled={submitSheet.isPending} onClick={() => setConfirmSubmit(false)}>
                Quay lại
              </Button>
              <Button disabled={submitSheet.isPending} onClick={handleConfirmSubmit}>
                <Send />
                {submitSheet.isPending ? 'Đang nộp...' : isSubmitted ? 'Xác nhận nộp lại' : 'Xác nhận nộp'}
              </Button>
            </>
          ) : (
            <>
              <Button variant="outline" disabled={isBusy} onClick={requestClose}>
                Đóng
              </Button>
              {canEdit && (
                <>
                  {/* Phiếu đã nộp không lưu nháp được (BE trả 3118) → chỉ còn "Nộp lại" */}
                  {!isSubmitted && (
                    <Button variant="outline" disabled={isBusy} onClick={handleSaveDraft}>
                      <FileDown />
                      {saveDraft.isPending ? 'Đang lưu...' : 'Lưu nháp'}
                    </Button>
                  )}
                  <Button disabled={isBusy} onClick={handleSubmitClick}>
                    <Send />
                    {isSubmitted ? 'Nộp lại' : 'Nộp phiếu'}
                  </Button>
                </>
              )}
            </>
          )}
        </div>
      </DialogContent>
    </Dialog>
  )
}
