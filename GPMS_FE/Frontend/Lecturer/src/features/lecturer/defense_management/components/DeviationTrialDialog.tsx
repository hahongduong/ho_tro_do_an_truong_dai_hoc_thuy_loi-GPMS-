import React, { useEffect, useState } from 'react'
import { RotateCcw } from 'lucide-react'
import { isApiError } from '@/shared/types'
import { cn } from '@/shared/utils/cn'
import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Skeleton,
} from '@/shared/components/ui'
import { useDefenseGraderSheet, useDefenseScoreTrialPreview } from '../hooks/useDefenseEvaluation'
import type {
  CouncilMemberRole,
  DefenseScoreBoard,
  DefenseScoreEntry,
  DefenseScoreGroup,
  DefenseScoreTrialRequest,
  DefenseScoreTrialResult,
} from '../types'

const SCORE_REGEX = /^(10(\.0)?|[0-9](\.[0-9])?)$/
const TRIAL_DELAY_MS = 300

export interface DeviationTarget {
  defenseAssignmentPublicId: string
  group: DefenseScoreGroup
  /** Mã giảng viên chấm (không dựa vào vị trí trên bảng) */
  graderPublicId: string
  teacherName: string
  roleLabel: string
}

// Mã lỗi BE: người chấm không còn trong bảng điểm hoặc chưa nộp phiếu
const GRADER_SHEET_NOT_FOUND = 3208

interface DeviationTrialDialogProps {
  target: DeviationTarget
  /** Bảng điểm thật hiện tại của sinh viên (giá trị "trước") */
  board: DefenseScoreBoard
  /** undefined: người chấm không còn trong bảng điểm hiện tại */
  entry: DefenseScoreEntry | undefined
  /** Danh sách chấm đã đổi: nơi gọi tải lại bảng điểm */
  onStale?: () => void
  onClose: () => void
}

/**
 * Sửa thử khi điểm lệch: sửa trực tiếp các điểm thành phần (điểm GVHD, GVPB 1, GVPB 2, điểm từng thành viên Hội đồng)
 * để xem điểm Hội đồng, điểm tổng kết, kết quả và độ lệch thay đổi ra sao, cho tới khi hết lệch.
 * CHỈ XEM THỬ, KHÔNG LƯU: không có nút Lưu, đóng popup là bỏ hết giá trị đã sửa.
 */
export const DeviationTrialDialog: React.FC<DeviationTrialDialogProps> = ({
  target,
  board,
  entry,
  onStale,
  onClose,
}) => {
  // Phiếu của người được bấm: lấy bộ điểm gốc chưa làm tròn (trialInput) để tính thử đúng như điểm thật
  const sheet = useDefenseGraderSheet(target, board.version)

  const isGraderGone = isApiError(sheet.error) && sheet.error.code === GRADER_SHEET_NOT_FOUND
  useEffect(() => {
    if (isGraderGone) onStale?.()
    // onStale đổi mỗi lần render ở nơi gọi, chỉ cần gọi khi trạng thái lỗi đổi
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isGraderGone])

  // Bộ điểm thật đổi (có người nộp lại phiếu) thì nạp lại ô nhập, tránh coi điểm cũ là giá trị người xem tự sửa
  const trialInput = sheet.data?.trialInput ?? null
  const signature = sheet.data ? JSON.stringify(trialInput) : ''
  const [version, setVersion] = useState({ signature: '', isUpdated: false })
  if (signature && signature !== version.signature) {
    setVersion({ signature, isUpdated: version.signature !== '' })
  }
  const canShow = Boolean(sheet.data && entry) && !sheet.isError

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-2xl max-h-[92vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Sửa thử điểm lệch</DialogTitle>
          <DialogDescription className="text-xs text-slate-500">
            {sheet.data ? `Sinh viên ${sheet.data.studentName} · ` : ''}
            Đang lệch: {target.roleLabel} — {target.teacherName}
          </DialogDescription>
        </DialogHeader>

        <p className="text-xs font-bold text-amber-900 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2">
          Chế độ xem thử – không lưu. Sửa các điểm thành phần để xem khi nào hết lệch. Muốn đổi điểm thật, người
          chấm tự sửa và nộp lại phiếu của mình.
        </p>

        {version.isUpdated && canShow && (
          <p role="status" className="text-xs font-bold text-blue-800 bg-blue-50 border border-blue-200 rounded-lg px-3 py-2">
            Bảng điểm vừa được cập nhật. Các giá trị xem thử đã được đặt lại theo điểm mới.
          </p>
        )}

        {sheet.isPending && <Skeleton className="h-48 w-full rounded-xl" />}
        {sheet.isError && (
          <p role="alert" className="text-sm font-semibold text-[#DC2626]">
            {isGraderGone
              ? 'Danh sách chấm đã thay đổi hoặc phiếu không còn ở trạng thái đã nộp. Hãy đóng và kiểm tra lại bảng điểm.'
              : isApiError(sheet.error)
                ? sheet.error.message
                : 'Không tải được bảng điểm.'}
          </p>
        )}
        {!entry && !sheet.isError && (
          <p role="alert" className="text-sm font-semibold text-[#DC2626]">
            Người chấm này không còn trong bảng điểm hiện tại. Hãy đóng và kiểm tra lại bảng điểm.
          </p>
        )}
        {canShow && !trialInput && (
          <p className="text-xs font-semibold text-amber-800">
            Chưa đủ điểm để tính thử (cần điểm của mọi GVHD, 2 GVPB và ít nhất 3 thành viên Hội đồng).
          </p>
        )}
        {canShow && trialInput ? (
          <TrialForm
            key={signature}
            defenseAssignmentPublicId={target.defenseAssignmentPublicId}
            target={target}
            targetIndex={trialInput.targetIndex}
            input={trialInput}
            board={board}
            onClose={onClose}
          />
        ) : (
          <DialogFooter>
            <Button type="button" variant="outline" onClick={onClose}>
              Đóng
            </Button>
          </DialogFooter>
        )}
      </DialogContent>
    </Dialog>
  )
}

const RESULT_TEXT: Record<string, string> = { PASSED: 'Đạt', FAILED: 'Không đạt', PENDING: '—' }

const score1 = (value: number | null | undefined) => (typeof value === 'number' ? value.toFixed(1) : '—')

// Làm tròn 1 chữ số kiểu HALF_UP như BE (toFixed của JS cho 8.45 → "8.4" do sai số dấu phẩy động)
const round1 = (value: number) => (Math.round(value * 10 + 1e-9) / 10).toFixed(1)

type ScoreList = keyof DefenseScoreTrialRequest

const LIST_OF_GROUP: Record<DefenseScoreGroup, ScoreList> = {
  ADVISOR: 'advisorScores',
  EXAMINER: 'examinerScores',
  COUNCIL: 'councilScores',
}

const RESULT_LIST: Record<ScoreList, 'advisors' | 'examiners' | 'council'> = {
  advisorScores: 'advisors',
  examinerScores: 'examiners',
  councilScores: 'council',
}

const ROLE_LABEL: Record<CouncilMemberRole, string> = {
  CHAIRPERSON: 'Chủ tịch',
  SECRETARY: 'Thư ký',
  COUNCIL_MEMBER: 'Ủy viên',
}

interface ScoreField {
  /** Khóa ô nhập: `<list>-<index>` */
  key: string
  list: ScoreList
  index: number
  label: string
  /** Điểm thật chưa làm tròn */
  raw: number
}

/**
 * Nhãn từng điểm thành phần. Thứ tự giống BE: GVHD chính rồi GV đồng hướng dẫn; GVPB 1, 2;
 * thành viên Hội đồng đã nộp phiếu theo thứ tự bảng điểm. Không khớp số lượng thì dùng nhãn chung.
 */
function buildFields(input: DefenseScoreTrialRequest, board: DefenseScoreBoard): ScoreField[] {
  const advisorEntries = [board.advisor, board.coAdvisor].filter((e): e is DefenseScoreEntry => Boolean(e))
  const councilEntries = board.council.filter((e) => e.status === 'SUBMITTED')
  const name = (entries: DefenseScoreEntry[], length: number, i: number) =>
    entries.length === length ? ` — ${entries[i].teacherName}` : ''

  return [
    ...input.advisorScores.map((raw, i) => ({
      list: 'advisorScores' as const,
      index: i,
      raw,
      label: `${i === 0 ? 'Điểm hướng dẫn' : 'Điểm đồng hướng dẫn'}${name(advisorEntries, input.advisorScores.length, i)}`,
    })),
    ...input.examinerScores.map((raw, i) => ({
      list: 'examinerScores' as const,
      index: i,
      raw,
      label: `Điểm phản biện ${i + 1}${name(board.examiners, input.examinerScores.length, i)}`,
    })),
    ...input.councilScores.map((raw, i) => {
      const matched = councilEntries.length === input.councilScores.length ? councilEntries[i] : undefined
      const role = matched?.role ? ROLE_LABEL[matched.role] ?? 'Thành viên' : `Thành viên ${i + 1}`
      return {
        list: 'councilScores' as const,
        index: i,
        raw,
        label: `${role}${matched ? ` — ${matched.teacherName}` : ''}`,
      }
    }),
  ].map((f) => ({ ...f, key: `${f.list}-${f.index}` }))
}

interface TrialFormProps {
  defenseAssignmentPublicId: string
  target: DeviationTarget
  targetIndex: number
  input: DefenseScoreTrialRequest
  board: DefenseScoreBoard
  onClose: () => void
}

const TrialForm: React.FC<TrialFormProps> = ({
  defenseAssignmentPublicId,
  target,
  targetIndex,
  input,
  board,
  onClose,
}) => {
  const fields = buildFields(input, board)
  const original = () => Object.fromEntries(fields.map((f) => [f.key, round1(f.raw)]))
  const [values, setValues] = useState<Record<string, string>>(original)

  const trimmed = (key: string) => (values[key] ?? '').replace(',', '.').trim()
  const isValid = fields.every((f) => SCORE_REGEX.test(trimmed(f.key)))

  // Ô chưa sửa thì gửi điểm thật chưa làm tròn, để "xem thử" ban đầu trùng điểm thật
  let request: DefenseScoreTrialRequest | null = null
  if (isValid) {
    const valueOf = (f: ScoreField) => (values[f.key] === round1(f.raw) ? f.raw : Number(trimmed(f.key)))
    const listOf = (list: ScoreList) => fields.filter((f) => f.list === list).map(valueOf)
    request = {
      advisorScores: listOf('advisorScores'),
      examinerScores: listOf('examinerScores'),
      councilScores: listOf('councilScores'),
    }
  }
  const requestKey = request ? JSON.stringify(request) : ''

  // Chờ người dùng ngừng gõ rồi mới gọi API tính thử
  const [debouncedKey, setDebouncedKey] = useState(requestKey)
  useEffect(() => {
    const timer = setTimeout(() => setDebouncedKey(requestKey), TRIAL_DELAY_MS)
    return () => clearTimeout(timer)
  }, [requestKey])

  const trial = useDefenseScoreTrialPreview(defenseAssignmentPublicId, debouncedKey)
  // Chỉ hiện kết quả khi khớp đúng giá trị đang nhập
  const result: DefenseScoreTrialResult | undefined =
    requestKey && requestKey === debouncedKey ? trial.data : undefined

  const targetKey = `${LIST_OF_GROUP[target.group]}-${targetIndex}`

  const comparison: Array<[string, string, string]> = [
    ['Điểm TB Hội đồng', score1(board.councilScore), score1(result?.councilScore)],
    ['Điểm tổng kết', score1(board.finalScore), score1(result?.finalScore)],
    ['Kết quả', RESULT_TEXT[board.result ?? 'PENDING'], result ? RESULT_TEXT[result.result] : '—'],
    [
      'Còn điểm lệch',
      board.hasDeviation ? 'Có' : 'Không',
      result ? (result.hasDeviation ? 'Có' : 'Không (hết lệch)') : '—',
    ],
  ]

  return (
    <div className="space-y-3">
      <div className="border border-slate-200 rounded-xl overflow-x-auto">
        <table className="w-full text-xs" aria-label="Điểm thành phần">
          <thead className="bg-slate-50 text-[11px] font-bold text-slate-500">
            <tr>
              <th className="py-2 px-3 text-left">Điểm thành phần</th>
              <th className="py-2 px-2 w-20 text-center">Hiện tại</th>
              <th className="py-2 px-3 w-28 text-center">Điểm thử (0–10)</th>
              <th className="py-2 px-3 w-28 text-center">Độ lệch thử</th>
            </tr>
          </thead>
          <tbody>
            {fields.map((f) => {
              const invalid = !SCORE_REGEX.test(trimmed(f.key))
              const trialEntry = result?.[RESULT_LIST[f.list]]?.[f.index]
              const isTarget = f.key === targetKey
              return (
                <tr key={f.key} className={cn('border-t border-slate-100', isTarget && 'bg-amber-50/60')}>
                  <td className={cn('py-2 px-3 text-slate-800', isTarget && 'font-bold')}>{f.label}</td>
                  <td className="py-2 px-2 text-center text-slate-500">{round1(f.raw)}</td>
                  <td className="py-2 px-3 text-center">
                    <input
                      aria-label={`Điểm thử ${f.label}`}
                      aria-invalid={invalid}
                      inputMode="decimal"
                      value={values[f.key] ?? ''}
                      onChange={(e) => setValues((v) => ({ ...v, [f.key]: e.target.value }))}
                      className={cn(
                        'w-16 text-center font-bold py-1 rounded-lg border',
                        invalid ? 'border-[#DC2626] text-[#DC2626] bg-rose-50' : 'border-slate-200',
                      )}
                    />
                  </td>
                  <td
                    className={cn(
                      'py-2 px-3 text-center font-semibold',
                      trialEntry?.deviated ? 'text-[#DC2626]' : 'text-slate-500',
                    )}
                  >
                    {trialEntry?.deviation != null
                      ? `${trialEntry.deviation.toFixed(2)}${trialEntry.deviated ? ' (lệch)' : ''}`
                      : '—'}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>

      {!isValid && (
        <p role="alert" className="text-xs font-bold text-[#DC2626]">
          Mỗi điểm phải từ 0 đến 10, tối đa 1 chữ số thập phân.
        </p>
      )}
      {trial.isError && result === undefined && requestKey === debouncedKey && (
        <p role="alert" className="text-xs font-bold text-[#DC2626]">
          {isApiError(trial.error) ? trial.error.message : 'Không tính thử được điểm, vui lòng thử lại.'}
        </p>
      )}

      <table className="w-full text-xs border border-slate-200 rounded-xl" aria-label="So sánh kết quả">
        <thead className="bg-blue-50/60 text-[11px] font-bold text-slate-600">
          <tr>
            <th className="py-2 px-3 text-left">Kết quả</th>
            <th className="py-2 px-3 w-32 text-center">Hiện tại</th>
            <th className="py-2 px-3 w-32 text-center">Xem thử</th>
          </tr>
        </thead>
        <tbody>
          {comparison.map(([label, before, after]) => (
            <tr key={label} className="border-t border-slate-100">
              <th scope="row" className="py-1.5 px-3 text-left font-medium text-slate-700">
                {label}
              </th>
              <td className="py-1.5 px-3 text-center text-slate-500">{before}</td>
              <td className="py-1.5 px-3 text-center font-bold text-[#1565C0]">{after}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <DialogFooter>
        <Button
          type="button"
          variant="outline"
          onClick={() => setValues(original())}
          className="inline-flex items-center gap-1.5"
        >
          <RotateCcw className="w-3.5 h-3.5" /> Về điểm hiện tại
        </Button>
        <Button type="button" onClick={onClose}>
          Đóng
        </Button>
      </DialogFooter>
    </div>
  )
}

export default DeviationTrialDialog
