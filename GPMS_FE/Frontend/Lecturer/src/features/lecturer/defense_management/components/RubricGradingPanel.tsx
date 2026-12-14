import React, { useEffect, useMemo, useState } from 'react'
import {
  AlertCircle,
  CheckCircle2,
  Lock,
  Save,
  Send,
  XCircle,
} from 'lucide-react'
import { isApiError } from '@/shared/types'
import {
  Button,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Skeleton,
} from '@/shared/components/ui'
import { formatDate } from '@/shared/utils'
import { useMyInfo } from '@/features/auth'
import {
  useExaminerEvaluation,
  useSaveExaminerEvaluation,
} from '../hooks/useExaminerReview'
import { examinerReviewService } from '../services/examinerReview.service'
import { MeetingLocation } from './MeetingLocation'
import { decisionByScore, REVIEW_PASS_SCORE, weightedTotal } from '../utils/reviewEligibility'
import { RubricSheetExportActions } from './RubricSheetExportActions'
import { RubricScoreTable } from './RubricScoreTable'
import type {
  ExaminerEvaluation,
  ExaminerEvaluationRequest,
  MyExaminerAssignment,
} from '../types'

const SCORE_REGEX = /^(10(\.0)?|[0-9](\.[0-9])?)$/

interface RubricGradingFormProps {
  evaluation: ExaminerEvaluation
  assignment: MyExaminerAssignment
  lecturerName: string
  onDirtyChange?: (isDirty: boolean) => void
}

const RubricGradingForm: React.FC<RubricGradingFormProps> = ({
  evaluation,
  assignment,
  lecturerName,
  onDirtyChange,
}) => {
  const saveMutation = useSaveExaminerEvaluation(
    evaluation.examinerAssignmentPublicId,
  )

  const isLocked = !evaluation.editable || !evaluation.gradingOpen
  // Trong buổi bảo vệ (điểm bị lệch): chỉ sửa điểm, nhận xét và nộp lại phiếu tới khi Hoàn tất bảo vệ
  const defenseOnly = evaluation.defenseEditing

  // Form states
  const [criteriaScores, setCriteriaScores] = useState<Record<string, string>>(
    () => {
      const initial: Record<string, string> = {}
      evaluation.sheet.groups.forEach((g) => {
        g.criteria.forEach((c) => {
          initial[c.criteriaPublicId] =
            c.score !== null && c.score !== undefined ? String(c.score) : ''
        })
      })
      return initial
    },
  )

  const [scoreErrors, setScoreErrors] = useState<Record<string, string>>({})
  const [generalComment, setGeneralComment] = useState(
    () => evaluation.sheet.generalComment ?? '',
  )
  const [question1, setQuestion1] = useState(() => evaluation.question1 ?? '')
  const [question2, setQuestion2] = useState(() => evaluation.question2 ?? '')
  const [serverError, setServerError] = useState<string | null>(null)

  // So với bản đã lưu để cảnh báo trước khi rời phiếu
  const snapshot = JSON.stringify([criteriaScores, generalComment, question1, question2])
  const [savedSnapshot, setSavedSnapshot] = useState(snapshot)
  const isDirty = !isLocked && snapshot !== savedSnapshot

  useEffect(() => {
    onDirtyChange?.(isDirty)
    return () => onDirtyChange?.(false)
  }, [isDirty, onDirtyChange])


  // Hộp xác nhận trước khi nộp phiếu chính thức (giống Chấm điểm Hội đồng)
  const [confirmOpen, setConfirmOpen] = useState(false)

  // Điểm của từng tiêu chí đã nhập hợp lệ (kèm trọng số)
  const enteredScores = useMemo(
    () =>
      evaluation.sheet.groups
        .flatMap((g) => g.criteria)
        .map((c) => ({ weight: c.weight, value: criteriaScores[c.criteriaPublicId]?.trim() ?? '' })),
    [evaluation, criteriaScores],
  )
  const validScores = enteredScores
    .filter((c) => SCORE_REGEX.test(c.value))
    .map((c) => ({ weight: c.weight, score: parseFloat(c.value) }))
  const calculatedTotal = weightedTotal(validScores)
  const rubricGroups = useMemo(
    () =>
      evaluation.sheet.groups.map((g) => ({
        id: g.groupPublicId,
        name: g.name,
        criteria: g.criteria.map((c) => ({ id: c.criteriaPublicId, name: c.name, weight: c.weight })),
      })),
    [evaluation.sheet.groups],
  )
  const isFullyScored = enteredScores.length > 0 && validScores.length === enteredScores.length

  // Trong buổi bảo vệ quyết định "đủ điều kiện" được giữ nguyên nên điểm không được xuống dưới mức đạt
  const isBelowPassInDefense =
    !isLocked && defenseOnly && isFullyScored && calculatedTotal < REVIEW_PASS_SCORE
  const belowPassMessage = `Sinh viên đã ra Hội đồng: điểm phiếu phải từ ${REVIEW_PASS_SCORE} trở lên, không thể lưu điểm ${calculatedTotal.toFixed(1)}.`

  // Điều kiện bảo vệ: đang chấm thì tự tính theo điểm đang nhập; phiếu khóa hoặc đang trong buổi bảo vệ
  // (quyết định không đổi) thì hiện quyết định đã lưu
  const eligibility =
    isLocked || defenseOnly
      ? evaluation.decision
      : isFullyScored
        ? decisionByScore(calculatedTotal)
        : null

  const handleScoreChange = (criteriaId: string, val: string) => {
    setCriteriaScores((prev) => ({ ...prev, [criteriaId]: val }))
    if (scoreErrors[criteriaId]) {
      setScoreErrors((prev) => {
        const next = { ...prev }
        delete next[criteriaId]
        return next
      })
    }
    if (serverError) setServerError(null)
  }

  const validateScores = (requireAll: boolean): boolean => {
    const errors: Record<string, string> = {}
    let isValid = true

    evaluation.sheet.groups.forEach((g) => {
      g.criteria.forEach((c) => {
        const valStr = criteriaScores[c.criteriaPublicId]?.trim() ?? ''
        if (!valStr) {
          if (requireAll) {
            errors[c.criteriaPublicId] = 'Vui lòng nhập điểm'
            isValid = false
          }
        } else if (!SCORE_REGEX.test(valStr)) {
          errors[c.criteriaPublicId] = 'Điểm từ 0 đến 10, lẻ 1 chữ số'
          isValid = false
        } else {
          const num = parseFloat(valStr)
          if (num < 0 || num > 10) {
            errors[c.criteriaPublicId] = 'Điểm từ 0 – 10'
            isValid = false
          }
        }
      })
    })

    setScoreErrors(errors)
    return isValid
  }

  // confirmed = true khi người dùng đã bấm "Xác nhận nộp phiếu" trong hộp xác nhận
  const doSubmit = (submit: boolean, confirmed = false) => {
    setServerError(null)

    if (!validateScores(submit)) {
      setServerError(
        submit
          ? 'Vui lòng chấm điểm đầy đủ và hợp lệ cho tất cả các tiêu chí trước khi nộp phiếu.'
          : 'Có một số điểm tiêu chí chưa đúng định dạng. Vui lòng kiểm tra lại.',
      )
      return
    }

    if (isBelowPassInDefense) {
      setServerError(belowPassMessage)
      return
    }

    // Nộp phiếu (không áp dụng cho lưu nháp và sửa điểm trong buổi bảo vệ): bắt buộc nhận xét + 2 câu hỏi
    if (submit && !defenseOnly) {
      const missing = [
        !generalComment.trim() && 'Nhận xét',
        !question1.trim() && 'Câu hỏi 1',
        !question2.trim() && 'Câu hỏi 2',
      ].filter(Boolean)
      if (missing.length > 0) {
        setServerError(`Vui lòng nhập ${missing.join(', ')} trước khi nộp phiếu.`)
        return
      }
    }

    // Dữ liệu hợp lệ: nộp chính thức thì hỏi xác nhận trước, chưa gửi request
    if (submit && !confirmed) {
      setConfirmOpen(true)
      return
    }

    const payload: ExaminerEvaluationRequest = {
      criteriaScores: Object.entries(criteriaScores).map(([id, val]) => ({
        criteriaPublicId: id,
        score: val.trim() !== '' ? parseFloat(val.trim()) : null,
      })),
      generalComment: generalComment.trim() || null,
      question1: question1.trim() || null,
      question2: question2.trim() || null,
      submit,
    }

    saveMutation.mutate(payload, {
      onSuccess: () => setSavedSnapshot(snapshot),
      onSettled: () => setConfirmOpen(false),
      onError: (err) => {
        if (isApiError(err)) {
          setServerError(
            err.message || 'Không thể lưu phiếu phản biện. Vui lòng thử lại.',
          )
        } else {
          setServerError('Có lỗi xảy ra, vui lòng thử lại.')
        }
      },
    })
  }



  const coExaminerName = assignment.coExaminer
    ? `${assignment.coExaminer.academicTitle ? `${assignment.coExaminer.academicTitle} ` : ''}${assignment.coExaminer.fullName}`
    : 'Chưa phân công'

  const coExaminerSchedule = assignment.coExaminer?.reviewDate && assignment.coExaminer?.reviewStartTime
    ? `${formatDate(assignment.coExaminer.reviewDate, 'short')} ${assignment.coExaminer.reviewStartTime}${assignment.coExaminer.reviewEndTime ? `–${assignment.coExaminer.reviewEndTime}` : ''}${assignment.coExaminer.reviewLocation ? ` · ${assignment.coExaminer.reviewLocation}` : ''}`
    : 'Chưa có lịch'

  const scheduleDisplay =
    assignment.reviewDate && assignment.reviewStartTime
      ? `${formatDate(assignment.reviewDate, 'short')} - ${assignment.reviewStartTime}`
      : 'Chưa có lịch'

  return (
    <div className="space-y-6">
      {/* 1. Header Title & Report Button */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-100 pb-4">
        <div>
          <h2 className="text-base font-bold text-[#1565C0] tracking-tight uppercase">
            Rubric đánh giá đồ án tốt nghiệp dành cho cán bộ đọc phản biện
          </h2>
        </div>

        {/* Không còn bước tải file nhận xét: phiếu chấm sau khi bấm Nộp chính là bản nhận xét phản biện */}
      </div>

      {/* Lock Banner if locked */}
      {isLocked && (
        <div className="bg-amber-50 border border-amber-200 text-amber-800 rounded-xl p-3.5 flex items-start gap-2.5 text-xs">
          <Lock className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
          <div>
            <span className="font-bold">Phiếu phản biện đang khóa: </span>
            <span>
              {!evaluation.editable
                ? 'Sinh viên đã được xếp ca bảo vệ hoặc hoàn tất.'
                : `Chỉ chấm từ ${evaluation.gradingStartAt ? formatDate(evaluation.gradingStartAt, 'short') : ''}${evaluation.gradingCloseAt ? ` đến ${formatDate(evaluation.gradingCloseAt, 'short')}` : ''}.`}
            </span>
          </div>
        </div>
      )}

      {defenseOnly && !isLocked && (
        <div className="flex items-start gap-2.5 p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900">
          <AlertCircle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
          <span>
            <span className="font-bold">Đang trong buổi bảo vệ: </span>
            chỉ sửa điểm, nhận xét và nộp lại phiếu (khi điểm bị lệch), được sửa tới khi Chủ tịch bấm Hoàn tất bảo vệ.
            Không đổi được quyết định phản biện, câu hỏi hay file nhận xét.
          </span>
        </div>
      )}

      {/* 2. Three Info Cards matching Image 1 */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-3.5">
        {/* Card 1: GV Hướng Dẫn */}
        <div className="bg-slate-50/80 border border-slate-200/80 rounded-xl p-3.5 space-y-1">
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">
            GV Hướng dẫn
          </div>
          <div className="font-bold text-xs text-slate-900 truncate">
            {assignment.supervisorName || 'Chưa cập nhật'}
          </div>
          {assignment.coSupervisorName && (
            <div className="text-[11px] text-slate-500 truncate">Đồng HD: {assignment.coSupervisorName}</div>
          )}
          <div className="text-[11px] text-slate-500 flex flex-wrap items-center gap-1.5">
            <span>
              Điểm HD:{' '}
              <strong className="text-slate-800 font-semibold">
                {assignment.sheetStatus !== 'SUBMITTED'
                  ? 'Hiện sau khi bạn nộp phiếu'
                  : (assignment.advisorScore?.toFixed(1) ?? 'Chưa có')}
              </strong>
            </span>
            <span>·</span>
            <span>
              Tỷ lệ trùng lặp:{' '}
              <strong className="text-slate-800 font-semibold">
                {assignment.plagiarismRate != null ? `${assignment.plagiarismRate}%` : 'Chưa có'}
              </strong>
            </span>
          </div>
        </div>

        {/* Card 2: Cặp GVPB */}
        <div className="bg-slate-50/80 border border-slate-200/80 rounded-xl p-3.5 space-y-1">
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">
            Cặp GVPB (Cặp {assignment.examinerOrder})
          </div>
          <div className="text-xs text-slate-700 truncate">
            Đồng PB: <strong className="text-slate-900 font-bold">{coExaminerName}</strong>
          </div>
          <div className="text-[11px] text-slate-500 truncate" title={`Lịch phản biện của đồng PB: ${coExaminerSchedule}`}>
            Lịch đồng PB: <span className="text-slate-700 font-medium">{coExaminerSchedule}</span>
          </div>
        </div>

        {/* Card 3: Lịch Phản Biện của tôi */}
        <div className="bg-slate-50/80 border border-slate-200/80 rounded-xl p-3.5 space-y-1">
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">
            Lịch phản biện của tôi
          </div>
          <div className="font-bold text-xs text-slate-900">
            {scheduleDisplay}
          </div>
          <div className="text-[11px] text-slate-500 truncate">
            <MeetingLocation location={assignment.reviewLocation} fallback="Chưa xếp phòng" />
          </div>
        </div>
      </div>

      {/* 3. Thông tin cán bộ & sinh viên: 5 dòng như phiếu Hội đồng */}
      <div className="space-y-1.5 text-xs text-slate-700 leading-relaxed border-b border-slate-100 pb-4">
        <div>
          <b>Họ và tên cán bộ phản biện:</b> {lecturerName}
        </div>
        <div>
          <b>Đơn vị công tác:</b> {assignment.examinerOrganization || 'Chưa cập nhật'}
        </div>
        <div>
          <b>Họ và tên sinh viên:</b> <span className="font-bold text-slate-900">{assignment.studentName}</span>
        </div>
        <div className="flex flex-wrap gap-x-4 gap-y-1">
          <div>
            <b>Mã sinh viên:</b> <span className="font-mono">{assignment.studentCode}</span>
          </div>
          <div>
            <b>Ngành học:</b> {assignment.majorName || '—'}
          </div>
          <div>
            <b>Lớp:</b> {assignment.className || '—'}
          </div>
        </div>
        <div>
          <b>Tên đề tài:</b>{' '}
          <span className="font-bold text-slate-900">{assignment.topicName || 'Chưa có tên đề tài'}</span>
        </div>
      </div>

      {/* 4. Nhận xét textarea */}
      <div className="space-y-1.5">
        <label className="block text-xs font-bold text-slate-900">
          Nhận xét: <span className="text-rose-600 font-extrabold">*</span>
        </label>
        <div className="text-[11.5px] text-slate-400 italic">
          Nêu rõ ưu, nhược điểm và những nội dung cần chỉnh sửa trong đồ án, câu hỏi (nếu có).
        </div>
        <textarea
          rows={3}
          disabled={isLocked}
          value={generalComment}
          onChange={(e) => setGeneralComment(e.target.value)}
          placeholder="Ưu điểm, nhược điểm, mức độ hoàn thiện của đồ án..."
          className="w-full text-xs p-3 rounded-xl border border-slate-200 bg-white focus:bg-white focus:ring-2 focus:ring-[#1565C0]/20 focus:border-[#1565C0] transition disabled:opacity-60"
        />
      </div>

      {/* 5. Câu hỏi 1 & Câu hỏi 2 */}
      <div className="space-y-3">
        <div className="space-y-1">
          <label className="text-xs font-bold text-slate-900">
            Câu hỏi 1 <span className="text-rose-500">*</span>
          </label>
          <textarea
            rows={2}
            disabled={isLocked || defenseOnly}
            value={question1}
            onChange={(e) => setQuestion1(e.target.value)}
            placeholder="Câu hỏi phản biện thứ nhất dành cho sinh viên..."
            className="w-full text-xs p-3 rounded-xl border border-slate-200 bg-white focus:bg-white focus:ring-2 focus:ring-[#1565C0]/20 focus:border-[#1565C0] transition disabled:opacity-60"
          />
        </div>

        <div className="space-y-1">
          <label className="text-xs font-bold text-slate-900">
            Câu hỏi 2 <span className="text-rose-500">*</span>
          </label>
          <textarea
            rows={2}
            disabled={isLocked || defenseOnly}
            value={question2}
            onChange={(e) => setQuestion2(e.target.value)}
            placeholder="Câu hỏi phản biện thứ hai dành cho sinh viên..."
            className="w-full text-xs p-3 rounded-xl border border-slate-200 bg-white focus:bg-white focus:ring-2 focus:ring-[#1565C0]/20 focus:border-[#1565C0] transition disabled:opacity-60"
          />
        </div>
      </div>

      {/* 6. Bảng tiêu chí đánh giá (Rubric) */}
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <label className="text-xs font-bold text-slate-900">
            Bảng tiêu chí đánh giá <span className="text-rose-500">*</span>
          </label>
          <span className="text-[11px] text-slate-400">
            Nhập điểm đánh giá theo thang 10
          </span>
        </div>

        <RubricScoreTable
          groups={rubricGroups}
          values={criteriaScores}
          onChange={handleScoreChange}
          disabled={isLocked}
          errors={scoreErrors}
          total={validScores.length > 0 ? calculatedTotal : null}
        />
      </div>

      {/* 7. Điều kiện bảo vệ: chỉ hiển thị, tự xác định theo điểm */}
      <div className="space-y-2 pt-1" role="group" aria-label="Điều kiện bảo vệ">
        <div className="text-xs font-bold text-slate-900">Điều kiện bảo vệ</div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 max-w-lg">
          <div
            aria-current={eligibility === 'APPROVED' ? 'true' : undefined}
            className={`p-3 rounded-xl border-2 flex items-center gap-2 ${eligibility === 'APPROVED'
                ? 'border-emerald-600 bg-emerald-50 text-emerald-900 ring-2 ring-emerald-500/20'
                : 'border-slate-200 bg-white text-slate-400'
              }`}
          >
            <CheckCircle2
              className={`w-4 h-4 ${eligibility === 'APPROVED' ? 'text-emerald-600' : 'text-slate-300'}`}
            />
            <span className="font-bold text-xs">Đủ điều kiện bảo vệ</span>
          </div>

          <div
            aria-current={eligibility === 'REJECTED' ? 'true' : undefined}
            className={`p-3 rounded-xl border-2 flex items-center gap-2 ${eligibility === 'REJECTED'
                ? 'border-rose-600 bg-rose-50 text-rose-900 ring-2 ring-rose-500/20'
                : 'border-slate-200 bg-white text-slate-400'
              }`}
          >
            <XCircle
              className={`w-4 h-4 ${eligibility === 'REJECTED' ? 'text-rose-600' : 'text-slate-300'}`}
            />
            <span className="font-bold text-xs">Không đủ điều kiện bảo vệ</span>
          </div>
        </div>
        <p className="text-[11px] text-slate-500">
          {defenseOnly
            ? 'Trong buổi bảo vệ, quyết định phản biện được giữ nguyên.'
            : `Tự xác định theo điểm: từ ${REVIEW_PASS_SCORE} là đủ điều kiện. Quyết định được ghi nhận khi nộp phiếu.`}
        </p>
        {isBelowPassInDefense && (
          <p className="text-xs font-bold text-[#DC2626]">{belowPassMessage}</p>
        )}
      </div>


      {/* Server Error Alert */}
      {serverError && (
        <div
          role="alert"
          className="bg-rose-50 border border-rose-200 text-[#DC2626] text-xs font-semibold p-3.5 rounded-xl flex items-center gap-2"
        >
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{serverError}</span>
        </div>
      )}

      {/* Footer Buttons */}
      <div className="pt-4 border-t border-slate-100 flex flex-wrap items-center justify-between gap-3">
        <RubricSheetExportActions
          download={() => examinerReviewService.exportEvaluation(evaluation.examinerAssignmentPublicId)}
          savedFileUrl={evaluation.sheet.sheetFileUrl}
          savedFileName={evaluation.sheet.sheetFileName}
        />
      {!isLocked && (
        <div className="flex items-center justify-end gap-3">
          {/* Không lưu nháp trong buổi bảo vệ, và phiếu đã nộp chỉ nộp lại */}
          {!defenseOnly && evaluation.sheet.status !== 'SUBMITTED' && (
            <Button
              type="button"
              variant="outline"
              disabled={saveMutation.isPending}
              onClick={() => doSubmit(false)}
            >
              <Save className="w-3.5 h-3.5 mr-1.5" />
              Lưu nháp
            </Button>
          )}

          <Button
            type="button"
            disabled={saveMutation.isPending}
            onClick={() => doSubmit(true)}
          >
            <Send className="w-3.5 h-3.5 mr-1.5" />
            {saveMutation.isPending
              ? 'Đang nộp...'
              : evaluation.sheet.status === 'SUBMITTED'
                ? 'Nộp lại phiếu'
                : 'Nộp phiếu chính thức'}
          </Button>
        </div>
      )}
      </div>

      <Dialog open={confirmOpen} onOpenChange={(open) => !saveMutation.isPending && setConfirmOpen(open)}>
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle className="text-base font-bold text-slate-900">Xác nhận nộp phiếu phản biện</DialogTitle>
          </DialogHeader>
          <div className="text-xs text-slate-600 space-y-2.5">
            <div className="p-3 bg-slate-50 rounded-xl border border-slate-200 space-y-2">
              <div className="flex justify-between gap-3">
                <span className="font-semibold">Sinh viên:</span>
                <b className="text-slate-900 text-right">
                  {assignment.studentName} ({assignment.studentCode})
                </b>
              </div>
              <div className="flex justify-between gap-3">
                <span className="font-semibold">Phân công:</span>
                <b className="text-slate-800 text-right">
                  PB {assignment.examinerOrder} · {assignment.councilName}
                </b>
              </div>
              <div className="flex justify-between items-center gap-3">
                <span className="font-semibold">Điểm bạn chấm:</span>
                <span className="text-xl font-black text-[#1565C0]">
                  {calculatedTotal.toFixed(1)} <span className="text-xs text-slate-400">/ 10</span>
                </span>
              </div>
              {(eligibility === 'APPROVED' || eligibility === 'REJECTED') && (
                <div className="flex justify-between gap-3">
                  <span className="font-semibold">Điều kiện bảo vệ:</span>
                  <b className={eligibility === 'APPROVED' ? 'text-emerald-700' : 'text-rose-700'}>
                    {eligibility === 'APPROVED' ? 'Đủ điều kiện' : 'Không đủ điều kiện'}
                  </b>
                </div>
              )}
            </div>
            <p className="text-[11px] text-slate-500 italic">
              {defenseOnly
                ? 'Phiếu sẽ được nộp lại với điểm mới. Bạn vẫn sửa được tới khi Chủ tịch bấm Hoàn tất bảo vệ.'
                : 'Sau khi nộp, quyết định phản biện được ghi nhận chính thức. Hãy kiểm tra lại điểm, nhận xét và câu hỏi trước khi nộp.'}
            </p>
          </div>
          <DialogFooter>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setConfirmOpen(false)}
              disabled={saveMutation.isPending}
            >
              Xem lại
            </Button>
            <Button size="sm" onClick={() => doSubmit(true, true)} disabled={saveMutation.isPending}>
              {saveMutation.isPending ? 'Đang nộp...' : 'Xác nhận nộp phiếu'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

    </div>
  )
}

interface RubricGradingPanelProps {
  assignment: MyExaminerAssignment
  onDirtyChange?: (isDirty: boolean) => void
}

export const RubricGradingPanel: React.FC<RubricGradingPanelProps> = ({
  assignment,
  onDirtyChange,
}) => {
  const { data: myInfo } = useMyInfo()
  const { data: evaluation, isPending } = useExaminerEvaluation(
    assignment.examinerAssignmentPublicId,
  )

  const lecturerName = myInfo?.name || 'Giảng viên phản biện'

  if (isPending) {
    return (
      <div className="p-8 space-y-4">
        <Skeleton className="h-7 w-2/3" />
        <div className="grid grid-cols-3 gap-3">
          <Skeleton className="h-16 w-full rounded-xl" />
          <Skeleton className="h-16 w-full rounded-xl" />
          <Skeleton className="h-16 w-full rounded-xl" />
        </div>
        <Skeleton className="h-64 w-full rounded-xl" />
      </div>
    )
  }

  if (!evaluation) {
    return (
      <div className="p-12 text-center text-xs text-rose-600">
        Không thể tải phiếu chấm phản biện của sinh viên này. Vui lòng thử lại.
      </div>
    )
  }

  return (
    <RubricGradingForm
      key={
        evaluation.examinerAssignmentPublicId +
        (evaluation.sheet.updatedAt ?? '') +
        (evaluation.sheet.status ?? '')
      }
      evaluation={evaluation}
      assignment={assignment}
      lecturerName={lecturerName}
      onDirtyChange={onDirtyChange}
    />
  )
}
