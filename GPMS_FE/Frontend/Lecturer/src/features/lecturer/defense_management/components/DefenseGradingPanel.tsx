import React, { useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import {
  AlertTriangle,
  ArrowLeft,
  CalendarDays,
  CheckCircle2,
  ChevronRight,
  Clock,
  FileEdit,
  FileSignature,
  FileText,
  Lock,
  LockKeyhole,
  Save,
  Users,
} from 'lucide-react'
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
import { cn } from '@/shared/utils/cn'
import {
  useCouncilEvaluation,
  useCouncilGradingBoard,
  useCouncilScoreSummary,
  useDefenseScoreBoard,
  useDefenseScoreRealtime,
  useFinalizeDefenseSession,
  useSaveCouncilEvaluation,
} from '../hooks/useDefenseEvaluation'
import { useNow } from '../hooks/useNow'
import type {
  CouncilEvaluation,
  CouncilGradingBoard,
  CouncilGradingItem,
  CouncilMember,
  DefenseScoreBoard,
  DefenseSession,
} from '../types'
import { defenseEvaluationService } from '../services/defenseEvaluation.service'
import { RubricSheetExportActions } from './RubricSheetExportActions'
import { RubricScoreTable } from './RubricScoreTable'
import { StudentMinutesDialog } from './StudentMinutesDialog'
import { ProgressStatusBadge } from './ProgressStatusBadge'
import {
  SheetStatusBadge,
  StudentListBody,
  StudentListCard,
  StudentListFilter,
} from './StudentListPanel'
import { formatScoreVi, matchesStudentSearch } from '../utils/scoreFormat'
import { formatDateSlash } from '../utils/defenseDateUtils'
import {
  PROGRESS_ORDER,
  progressGroupOf,
  sessionProgress,
  type ProgressGroup,
  type ProgressStatus,
} from '../utils/progressStatus'

interface DefenseGradingPanelProps {
  councilPublicId: string
  members: CouncilMember[]
}

type GradingFilter = 'all' | 'ungraded' | 'graded'
type SessionFilter = 'all' | ProgressGroup

const SCORE_REGEX = /^(10(\.0)?|[0-9](\.[0-9])?)$/
const OUTLIER_DEVIATION = 1.5
const COUNCIL_SIZE = 5

const ROLE_LABEL: Record<CouncilMember['role'], string> = {
  CHAIRPERSON: 'Chủ tịch',
  SECRETARY: 'Thư ký',
  COUNCIL_MEMBER: 'Ủy viên',
}

const SESSION_TABS: { value: SessionFilter; label: string }[] = [
  { value: 'all', label: 'Tất cả' },
  { value: 'ongoing', label: 'Đang diễn ra' },
  { value: 'upcoming', label: 'Chưa bắt đầu' },
  { value: 'completed', label: 'Đã hoàn thành' },
]

const isGraded = (s: CouncilGradingItem) => s.mySheetStatus === 'SUBMITTED'
const hhmm = (time: string) => time.slice(0, 5)

/**
 * BƯỚC 14 – Pha 1: Thành viên Hội đồng chấm phiếu COUNCIL theo Rubric của học kỳ, chia theo CA bảo vệ.
 * Màn 1: danh sách ca (Chưa bắt đầu / Đang diễn ra / Đã hoàn thành). Màn 2 (bấm vào ca): sinh viên của ca + Rubric.
 * Chủ tịch / Thư ký "Chốt ca" → ca hoàn thành, không chấm / sửa được nữa, chỉ còn bảng điểm.
 * Ca đang mở lưu ở URL (?ca=...) để tải lại trang vẫn đúng ca.
 */
export const DefenseGradingPanel: React.FC<DefenseGradingPanelProps> = ({
  councilPublicId,
  members,
}) => {
  const { data: board, isPending, isError } = useCouncilGradingBoard(councilPublicId)
  const [searchParams, setSearchParams] = useSearchParams()
  const now = useNow()
  const selectedSessionId = searchParams.get('ca')

  const selectSession = (sessionPublicId: string | null) => {
    const next = new URLSearchParams(searchParams)
    if (sessionPublicId) next.set('ca', sessionPublicId)
    else next.delete('ca')
    setSearchParams(next)
  }

  if (isPending) {
    return (
      <div className="space-y-3">
        <Skeleton className="h-16 w-full rounded-2xl" />
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-3">
          <Skeleton className="h-40 rounded-2xl" />
          <Skeleton className="h-40 rounded-2xl" />
          <Skeleton className="h-40 rounded-2xl" />
        </div>
      </div>
    )
  }
  if (isError || !board) {
    return (
      <div className="bg-rose-50 border border-rose-200 text-rose-700 text-xs p-6 rounded-2xl">
        Không tải được danh sách chấm điểm hoặc vai trò của bạn trong Hội đồng không có quyền chấm điểm.
      </div>
    )
  }

  const session = (board.sessions ?? []).find((s) => s.sessionPublicId === selectedSessionId)
  if (!session) {
    return <SessionListView board={board} now={now} onSelect={selectSession} />
  }
  return (
    <SessionGradingView
      key={session.sessionPublicId}
      board={board}
      session={session}
      status={sessionProgress(session, now)}
      members={members}
      onBack={() => selectSession(null)}
    />
  )
}

// =========================================================================
// MÀN 1: DANH SÁCH CA BẢO VỆ
// =========================================================================

const SessionListView: React.FC<{
  board: CouncilGradingBoard
  now: Date
  onSelect: (sessionPublicId: string) => void
}> = ({ board, now, onSelect }) => {
  const [filter, setFilter] = useState<SessionFilter>('all')

  const items = useMemo(
    () =>
      (board.sessions ?? [])
        .map((session) => {
          const students = board.students.filter((s) => s.sessionPublicId === session.sessionPublicId)
          return {
            session,
            status: sessionProgress(session, now),
            total: students.length,
            graded: students.filter(isGraded).length,
          }
        })
        .sort(
          (a, b) =>
            PROGRESS_ORDER[a.status] - PROGRESS_ORDER[b.status] ||
            `${a.session.sessionDate}${a.session.startTime}`.localeCompare(`${b.session.sessionDate}${b.session.startTime}`),
        ),
    [board, now],
  )
  const unassigned = board.students.filter((s) => !s.sessionPublicId).length
  const countOf = (f: SessionFilter) =>
    f === 'all' ? items.length : items.filter((i) => progressGroupOf(i.status) === f).length
  const visible = items.filter((i) => filter === 'all' || progressGroupOf(i.status) === filter)

  return (
    <div className="bg-white border border-slate-200/90 rounded-2xl shadow-xs overflow-hidden">
      <div className="px-5 py-4 border-b border-slate-100 flex flex-col md:flex-row md:items-center md:justify-between gap-3">
        <div>
          <h3 className="text-[14.5px] font-extrabold text-slate-900">Chọn ca bảo vệ để chấm điểm</h3>
          <p className="text-[11.5px] text-slate-500 mt-0.5">
            {board.councilName} · {items.length} ca · {board.students.length} sinh viên
          </p>
        </div>
        <div
          role="tablist"
          aria-label="Lọc ca theo trạng thái"
          className="inline-flex flex-wrap gap-1 bg-slate-100 p-1 rounded-xl border border-slate-200/80 w-fit"
        >
          {SESSION_TABS.map((tab) => {
            const active = filter === tab.value
            return (
              <button
                key={tab.value}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setFilter(tab.value)}
                className={cn(
                  'h-8 px-3 rounded-lg text-xs transition cursor-pointer whitespace-nowrap',
                  active ? 'bg-white text-[#1565C0] font-extrabold shadow-xs' : 'text-slate-600 hover:text-slate-900 font-bold',
                )}
              >
                {tab.label}
                <span
                  className={cn(
                    'ml-1.5 px-1.5 rounded-full text-[10.5px]',
                    active ? 'bg-blue-50 text-[#1565C0]' : 'bg-slate-200 text-slate-600',
                  )}
                >
                  {countOf(tab.value)}
                </span>
              </button>
            )
          })}
        </div>
      </div>

      {unassigned > 0 && (
        <div className="mx-5 mt-4 p-3 rounded-xl bg-amber-50 border border-amber-200 text-amber-800 text-xs flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0" />
          <span>
            Còn <b>{unassigned}</b> sinh viên chưa được xếp vào ca bảo vệ nào – chưa thể chấm điểm (Chủ tịch / Thư ký
            xếp ca ở tab Lịch bảo vệ).
          </span>
        </div>
      )}

      <div className="p-5">
        {items.length === 0 ? (
          <div className="py-14 text-center text-sm text-slate-400">
            Hội đồng chưa tạo ca bảo vệ nào. Chủ tịch / Thư ký tạo ca ở tab Lịch bảo vệ.
          </div>
        ) : visible.length === 0 ? (
          <div className="py-14 text-center text-sm text-slate-400">Không có ca nào ở trạng thái này.</div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-3">
            {visible.map(({ session, status, total, graded }) => (
              <SessionCard
                key={session.sessionPublicId}
                session={session}
                status={status}
                total={total}
                graded={graded}
                onClick={() => onSelect(session.sessionPublicId)}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  )
}

const CARD_TONE: Record<ProgressStatus, string> = {
  upcoming: 'border-slate-200 hover:border-slate-300',
  ongoing: 'border-blue-300 ring-2 ring-blue-100 hover:border-[#1565C0]',
  awaiting: 'border-amber-300 hover:border-amber-400',
  completed: 'border-emerald-200 bg-emerald-50/30 hover:border-emerald-300',
}

const SessionCard: React.FC<{
  session: DefenseSession
  status: ProgressStatus
  total: number
  graded: number
  onClick: () => void
}> = ({ session, status, total, graded, onClick }) => {
  const percent = total > 0 ? Math.round((graded / total) * 100) : 0
  return (
    <button
      type="button"
      onClick={onClick}
      className={cn(
        'text-left p-4 rounded-2xl border bg-white transition cursor-pointer hover:shadow-xs flex flex-col gap-3',
        CARD_TONE[status],
      )}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="font-extrabold text-[14px] text-slate-900 line-clamp-2">{session.name}</div>
        <ProgressStatusBadge status={status} />
      </div>

      <div className="space-y-1 text-xs text-slate-600">
        <div className="flex items-center gap-1.5">
          <CalendarDays className="w-3.5 h-3.5 text-slate-400" />
          <span className="font-semibold">{formatDateSlash(session.sessionDate)}</span>
        </div>
        <div className="flex items-center gap-1.5">
          <Clock className="w-3.5 h-3.5 text-slate-400" />
          <span className="font-mono font-semibold">
            {hhmm(session.startTime)} – {hhmm(session.endTime)}
          </span>
        </div>
        <div className="flex items-center gap-1.5">
          <Users className="w-3.5 h-3.5 text-slate-400" />
          <span>{total} sinh viên</span>
        </div>
      </div>

      <div className="space-y-1">
        <div className="flex items-center justify-between text-[11px]">
          <span className="text-slate-500">Bạn đã chấm</span>
          <b className="text-slate-800">
            {graded}/{total}
          </b>
        </div>
        <div className="h-1.5 rounded-full bg-slate-100 overflow-hidden">
          <div
            className={cn('h-full rounded-full', status === 'completed' ? 'bg-emerald-500' : 'bg-[#1565C0]')}
            style={{ width: `${percent}%` }}
          />
        </div>
      </div>

      <div className="flex items-center justify-between text-[11.5px] font-bold pt-1 border-t border-slate-100">
        <span className={status === 'completed' ? 'text-emerald-700' : 'text-[#1565C0]'}>
          {status === 'completed'
            ? 'Xem bảng điểm'
            : status === 'upcoming'
              ? 'Xem danh sách sinh viên'
              : 'Vào chấm điểm'}
        </span>
        <ChevronRight className="w-4 h-4 text-slate-400" />
      </div>
    </button>
  )
}

// =========================================================================
// MÀN 2: CHI TIẾT 1 CA (chấm điểm hoặc bảng điểm khi đã chốt)
// =========================================================================

const SessionGradingView: React.FC<{
  board: CouncilGradingBoard
  session: DefenseSession
  status: ProgressStatus
  members: CouncilMember[]
  onBack: () => void
}> = ({ board, session, status, members, onBack }) => {
  const [confirmOpen, setConfirmOpen] = useState(false)
  const finalizeMutation = useFinalizeDefenseSession()
  const students = useMemo(
    () => board.students.filter((s) => s.sessionPublicId === session.sessionPublicId),
    [board.students, session.sessionPublicId],
  )
  const isFinalized = status === 'completed'
  const canFinalize = Boolean(board.canFinalizeSession) && !isFinalized
  const myUngraded = students.filter((s) => !isGraded(s)).length

  return (
    <div className="space-y-3">
      {/* Thanh thông tin ca + nút Chốt ca */}
      <div className="bg-white border border-slate-200/90 rounded-2xl shadow-xs px-4 py-3 flex flex-col md:flex-row md:items-center md:justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          <button
            type="button"
            onClick={onBack}
            className="h-8.5 px-3 rounded-lg border border-slate-200 bg-slate-50 hover:bg-slate-100 text-slate-700 text-xs font-bold transition cursor-pointer inline-flex items-center gap-1.5 shrink-0"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            Danh sách ca
          </button>
          <div className="min-w-0">
            <div className="flex items-center gap-2 flex-wrap">
              <span className="font-extrabold text-[14.5px] text-slate-900 truncate">{session.name}</span>
              <ProgressStatusBadge status={status} />
            </div>
            <div className="text-[11.5px] text-slate-500 mt-0.5">
              {formatDateSlash(session.sessionDate)} · {hhmm(session.startTime)} – {hhmm(session.endTime)} ·{' '}
              {students.length} sinh viên
              {isFinalized && session.finalizedAt && ` · Chốt lúc ${formatDate(session.finalizedAt, 'full')}`}
            </div>
          </div>
        </div>

        {canFinalize && (
          <div className="flex items-center gap-2 shrink-0">
            {status === 'awaiting' && (
              <span className="text-[11px] text-amber-700 font-semibold hidden lg:inline">
                Ca đã hết giờ – chốt ca để khóa bảng điểm
              </span>
            )}
            <button
              type="button"
              disabled={status === 'upcoming' || finalizeMutation.isPending}
              title={status === 'upcoming' ? 'Chưa đến giờ bắt đầu ca, chưa thể chốt ca' : undefined}
              onClick={() => setConfirmOpen(true)}
              className={cn(
                'h-9 px-4 rounded-xl text-white text-xs font-bold cursor-pointer inline-flex items-center gap-1.5 shadow-2xs transition disabled:opacity-50 disabled:cursor-not-allowed',
                status === 'awaiting' ? 'bg-amber-600 hover:bg-amber-700' : 'bg-[#1565C0] hover:bg-[#0D47A1]',
              )}
            >
              <LockKeyhole className="w-4 h-4" />
              Chốt ca
            </button>
          </div>
        )}
      </div>

      {isFinalized ? (
        <FinalizedSessionScores board={board} students={students} />
      ) : (
        <SessionGradingWorkspace board={board} students={students} members={members} />
      )}

      <Dialog open={confirmOpen} onOpenChange={setConfirmOpen}>
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle className="text-base font-bold text-slate-900">Xác nhận chốt ca bảo vệ</DialogTitle>
          </DialogHeader>
          <div className="text-xs text-slate-600 space-y-2.5">
            <div className="p-3 bg-slate-50 rounded-xl border border-slate-200 space-y-1.5">
              <div className="flex justify-between">
                <span className="font-semibold">Ca bảo vệ:</span>
                <b className="text-slate-900">{session.name}</b>
              </div>
              <div className="flex justify-between">
                <span className="font-semibold">Thời gian:</span>
                <b className="text-slate-800">
                  {formatDateSlash(session.sessionDate)} · {hhmm(session.startTime)} – {hhmm(session.endTime)}
                </b>
              </div>
              <div className="flex justify-between">
                <span className="font-semibold">Số sinh viên:</span>
                <b className="text-slate-800">{students.length}</b>
              </div>
            </div>
            {myUngraded > 0 && (
              <div className="p-3 rounded-xl bg-amber-50 border border-amber-300 text-amber-900 flex gap-2">
                <AlertTriangle className="w-4 h-4 shrink-0 text-amber-600 mt-0.5" />
                <span>
                  Bạn còn <b>{myUngraded}</b> sinh viên chưa gửi điểm chính thức trong ca này.
                </span>
              </div>
            )}
            <p className="text-[11.5px] text-slate-500">
              Sau khi chốt, mọi thành viên Hội đồng <b>không thể chấm hoặc sửa điểm</b> của sinh viên trong ca này, ca
              cũng không sửa / xóa / xếp thêm sinh viên được nữa. Thao tác không thể hoàn tác.
            </p>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setConfirmOpen(false)} disabled={finalizeMutation.isPending}>
              Hủy
            </Button>
            <Button
              size="sm"
              disabled={finalizeMutation.isPending}
              onClick={() =>
                finalizeMutation.mutate(session.sessionPublicId, { onSettled: () => setConfirmOpen(false) })
              }
              className="bg-[#1565C0] hover:bg-[#0D47A1] text-white"
            >
              {finalizeMutation.isPending ? 'Đang chốt...' : 'Xác nhận chốt ca'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  )
}

/** Ca đã chốt: chỉ hiện bảng điểm của các thí sinh, không thao tác chấm */
const FinalizedSessionScores: React.FC<{
  board: CouncilGradingBoard
  students: CouncilGradingItem[]
}> = ({ board, students }) => {
  const { data: summary, isPending } = useCouncilScoreSummary(board.councilPublicId)
  const boardById = useMemo(
    () => new Map((summary ?? []).map((s) => [s.defenseAssignmentPublicId, s.board])),
    [summary],
  )

  return (
    <div className="bg-white border border-slate-200/90 rounded-2xl shadow-xs overflow-hidden">
      <div className="px-5 py-3.5 border-b border-slate-100 bg-emerald-50/50 flex items-center gap-2 text-xs text-emerald-800">
        <Lock className="w-4 h-4 shrink-0" />
        <span>Ca đã được chốt – bảng điểm chỉ để xem, không thể chấm hoặc sửa điểm.</span>
      </div>
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs border-collapse">
          <thead className="bg-slate-50 text-slate-600 text-[11px] font-bold uppercase tracking-wider border-b border-slate-200">
            <tr>
              <th className="py-3 px-4 w-12 text-center">STT</th>
              <th className="py-3 px-4 min-w-[180px]">Sinh viên</th>
              <th className="py-3 px-4 min-w-[220px]">Đề tài</th>
              <th className="py-3 px-4 text-center min-w-[90px]">Điểm của tôi</th>
              <th className="py-3 px-4 text-center min-w-[90px]">Phiếu HĐ</th>
              <th className="py-3 px-4 text-center min-w-[90px]">Điểm HĐ</th>
              <th className="py-3 px-4 text-center min-w-[100px]">Điểm tổng kết</th>
              <th className="py-3 px-4 text-center min-w-[100px]">Kết quả</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {students.length === 0 && (
              <tr>
                <td colSpan={8} className="py-10 text-center text-slate-400">
                  Ca không có sinh viên.
                </td>
              </tr>
            )}
            {students.map((s, idx) => {
              const sb = boardById.get(s.defenseAssignmentPublicId)
              const hidden = !sb || sb.scoreHidden
              return (
                <tr key={s.defenseAssignmentPublicId} className="hover:bg-slate-50/70">
                  <td className="py-3 px-4 text-center font-bold text-slate-400">{idx + 1}</td>
                  <td className="py-3 px-4">
                    <div className="font-bold text-slate-900">{s.studentName}</div>
                    <div className="text-[11px] text-slate-500 font-mono">{s.studentCode}</div>
                  </td>
                  <td className="py-3 px-4 text-slate-700">
                    <div className="line-clamp-2" title={s.topicName ?? ''}>
                      {s.topicName || '—'}
                    </div>
                  </td>
                  <td className="py-3 px-4 text-center font-extrabold text-[#1565C0]">
                    {isGraded(s) ? formatScoreVi(s.myScore) : <span className="text-slate-400 font-medium">Chưa chấm</span>}
                  </td>
                  <td className="py-3 px-4 text-center text-slate-700">
                    {isPending ? '…' : sb ? `${sb.submittedCouncilCount}/${COUNCIL_SIZE}` : '—'}
                  </td>
                  <td className="py-3 px-4 text-center font-bold text-slate-900">
                    {isPending ? '…' : hidden ? <HiddenScore /> : formatScoreVi(sb.councilScore)}
                  </td>
                  <td className="py-3 px-4 text-center font-bold text-slate-900">
                    {isPending ? '…' : hidden ? <HiddenScore /> : formatScoreVi(sb.finalScore)}
                  </td>
                  <td className="py-3 px-4 text-center">
                    {isPending ? '…' : hidden ? <HiddenScore /> : <ResultBadge result={sb.result} />}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>
    </div>
  )
}

const HiddenScore: React.FC = () => (
  <span className="text-slate-400 font-medium" title="Điểm chung chỉ hiện khi đủ phiếu theo quyền của bạn">
    Ẩn
  </span>
)

const ResultBadge: React.FC<{ result: DefenseScoreBoard['result'] }> = ({ result }) => {
  if (result === 'PASSED') {
    return (
      <span className="px-2 py-0.5 rounded-md text-[11px] font-bold border bg-emerald-50 text-emerald-700 border-emerald-200">
        Đạt
      </span>
    )
  }
  if (result === 'FAILED') {
    return (
      <span className="px-2 py-0.5 rounded-md text-[11px] font-bold border bg-rose-50 text-rose-700 border-rose-200">
        Không đạt
      </span>
    )
  }
  return <span className="text-slate-400 font-medium">Chưa có</span>
}

/** Ca chưa chốt: cột trái sinh viên của ca, cột phải phiếu chấm Rubric */
const SessionGradingWorkspace: React.FC<{
  board: CouncilGradingBoard
  students: CouncilGradingItem[]
  members: CouncilMember[]
}> = ({ board, students, members }) => {
  const [filter, setFilter] = useState<GradingFilter>('all')
  const [search, setSearch] = useState('')
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [minutesTarget, setMinutesTarget] = useState<string | null>(null)

  const filtered = students.filter(
    (s) =>
      (filter === 'graded' ? isGraded(s) : filter === 'ungraded' ? !isGraded(s) : true) &&
      matchesStudentSearch(search, s),
  )
  const active =
    students.find((s) => s.defenseAssignmentPublicId === selectedId) ?? filtered[0] ?? students[0]

  // Bảng điểm realtime của sinh viên đang chấm
  const activeIds = useMemo(
    () => (active ? [active.defenseAssignmentPublicId] : []),
    [active],
  )
  useDefenseScoreRealtime(activeIds, Boolean(board.canViewAllScores))

  const countGraded = students.filter(isGraded).length

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 h-full min-h-0">
      {/* CỘT TRÁI: sinh viên của ca. Màn lớn: dính theo khung nhìn, danh sách cuộn bên trong */}
      <div className="lg:col-span-4 bg-white border border-slate-200/90 rounded-2xl shadow-xs flex flex-col overflow-hidden min-h-[580px] lg:min-h-0 lg:sticky lg:top-[88px] lg:self-start lg:h-[calc(100vh-112px)]">
        <StudentListFilter<GradingFilter>
          options={[
            { value: 'all', label: 'Tất cả', count: students.length },
            { value: 'ungraded', label: 'Chưa chấm', count: students.length - countGraded },
            { value: 'graded', label: 'Đã chấm', count: countGraded },
          ]}
          value={filter}
          onChange={setFilter}
          search={search}
          onSearchChange={setSearch}
        />

        <StudentListBody
          isEmpty={filtered.length === 0}
          emptyText={
            students.length === 0 ? 'Ca này chưa có sinh viên.' : 'Không tìm thấy sinh viên nào phù hợp.'
          }
        >
          {filtered.map((sv) => (
            <StudentListCard
              key={sv.defenseAssignmentPublicId}
              studentName={sv.studentName}
              studentCode={sv.studentCode}
              meta={sv.slotOrder !== null ? `STT ${sv.slotOrder}` : board.councilName}
              topicName={sv.topicName}
              selected={sv.defenseAssignmentPublicId === active?.defenseAssignmentPublicId}
              onClick={() => setSelectedId(sv.defenseAssignmentPublicId)}
              badge={<SheetStatusBadge status={sv.mySheetStatus} score={sv.myScore} />}
              footer={
                <span className="text-slate-500 truncate">
                  GVHD: <b className="text-slate-700">{sv.supervisorName || '—'}</b>
                </span>
              }
            />
          ))}
        </StudentListBody>

        {/* Biên bản: Thư ký nộp */}
        <div className="p-3 border-t border-slate-200 bg-slate-50 flex items-center justify-between text-xs shrink-0">
          <div className="flex items-center gap-1.5 text-slate-600">
            <FileSignature className="w-4 h-4 text-[#1565C0]" />
            <span>
              Biên bản: <b>{active?.minutesStatus === 'FINALIZED' ? 'Đã nộp' : 'Thư ký nộp'}</b>
            </span>
          </div>
          {board.canViewMinutes && active && (
            <button
              type="button"
              onClick={() => setMinutesTarget(active.defenseAssignmentPublicId)}
              className="h-7.5 px-3 rounded-lg border border-slate-300 bg-white hover:bg-slate-100 text-slate-800 text-[11.5px] font-bold cursor-pointer inline-flex items-center gap-1 shadow-2xs"
            >
              <FileEdit className="w-3.5 h-3.5 text-[#1565C0]" />
              <span>
                {board.canEditMinutes && active.minutesStatus !== 'FINALIZED'
                  ? 'Lập & Nộp biên bản'
                  : 'Xem biên bản'}
              </span>
            </button>
          )}
        </div>
      </div>

      {/* CỘT PHẢI: Phiếu chấm Rubric */}
      <div className="lg:col-span-8 bg-white border border-slate-200/90 rounded-2xl shadow-xs flex flex-col overflow-hidden min-h-[580px]">
        {!active ? (
          <div className="p-12 text-center text-slate-400 text-sm">Vui lòng chọn sinh viên để tiến hành chấm điểm.</div>
        ) : (
          <EvaluationSection key={active.defenseAssignmentPublicId} board={board} item={active} />
        )}
      </div>

      <StudentMinutesDialog
        defenseAssignmentPublicId={minutesTarget}
        members={members}
        onClose={() => setMinutesTarget(null)}
      />
    </div>
  )
}

const EvaluationSection: React.FC<{ board: CouncilGradingBoard; item: CouncilGradingItem }> = ({
  board,
  item,
}) => {
  const { data: evaluation, isPending, isError } = useCouncilEvaluation(item.defenseAssignmentPublicId)
  const { data: scoreBoard } = useDefenseScoreBoard(item.defenseAssignmentPublicId)

  if (isPending) {
    return (
      <div className="p-6 space-y-3">
        <Skeleton className="h-6 w-2/3" />
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-64 w-full" />
      </div>
    )
  }
  if (isError || !evaluation) {
    return (
      <div className="m-6 bg-rose-50 border border-rose-200 text-rose-700 text-xs p-4 rounded-xl">
        Không tải được phiếu chấm. Học kỳ có thể chưa cấu hình Rubric phiếu Hội đồng.
      </div>
    )
  }
  return (
    <EvaluationForm
      // Phiếu thay đổi trên server → khởi tạo lại form
      key={`${evaluation.sheet.sheetPublicId ?? 'new'}-${evaluation.sheet.updatedAt ?? ''}-${evaluation.sheet.status ?? ''}`}
      board={board}
      item={item}
      evaluation={evaluation}
      scoreBoard={scoreBoard}
    />
  )
}

interface EvaluationFormProps {
  board: CouncilGradingBoard
  item: CouncilGradingItem
  evaluation: CouncilEvaluation
  scoreBoard: DefenseScoreBoard | undefined
}

// Điểm tham chiếu để cảnh báo điểm lệch (chỉ cảnh báo, không bắt buộc lý do):
// TB các thành viên khác đã nộp; chưa ai nộp thì TB 2 GVPB. Ủy viên chưa đủ 5/5 không thấy điểm → không cảnh báo.
function outlierReference(board: DefenseScoreBoard | undefined): { avg: number; title: string } | null {
  if (!board || board.scoreHidden) return null
  const others = board.council
    .filter((e) => !e.mine && e.status === 'SUBMITTED' && typeof e.score === 'number')
    .map((e) => e.score as number)
  if (others.length > 0) {
    return {
      avg: others.reduce((a, b) => a + b, 0) / others.length,
      title: `Điểm trung bình ${others.length} thành viên khác trong Hội đồng đã chấm`,
    }
  }
  const examiners = board.examiners
    .filter((e) => typeof e.score === 'number')
    .map((e) => e.score as number)
  if (examiners.length > 0) {
    return {
      avg: examiners.reduce((a, b) => a + b, 0) / examiners.length,
      title: 'Điểm trung bình của Giảng viên phản biện',
    }
  }
  return null
}

const EvaluationForm: React.FC<EvaluationFormProps> = ({ board, item, evaluation, scoreBoard }) => {
  const saveMutation = useSaveCouncilEvaluation(item.defenseAssignmentPublicId)
  const locked = !evaluation.editable || !evaluation.gradingOpen
  const criteria = evaluation.sheet.groups.flatMap((g) => g.criteria)

  const [scores, setScores] = useState<Record<string, string>>(() =>
    Object.fromEntries(
      criteria.map((c) => [c.criteriaPublicId, c.score !== null && c.score !== undefined ? String(c.score) : '']),
    ),
  )
  const [comment, setComment] = useState(evaluation.sheet.generalComment ?? '')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [commentError, setCommentError] = useState<string | null>(null)
  const [confirmOpen, setConfirmOpen] = useState(false)

  // Tổng điểm tạm tính = Σ điểm × trọng số / 100 (giống BE), làm tròn 1 chữ số
  const total = useMemo(() => {
    let sum = 0
    criteria.forEach((c) => {
      const v = Number(scores[c.criteriaPublicId])
      if (scores[c.criteriaPublicId] !== '' && !Number.isNaN(v)) sum += (v * c.weight) / 100
    })
    return Math.round(sum * 10) / 10
  }, [criteria, scores])
  const hasAnyScore = criteria.some((c) => (scores[c.criteriaPublicId] ?? '').trim() !== '')
  const rubricGroups = useMemo(
    () =>
      evaluation.sheet.groups.map((g) => ({
        id: g.groupPublicId,
        name: g.name,
        criteria: g.criteria.map((c) => ({ id: c.criteriaPublicId, name: c.name, weight: c.weight })),
      })),
    [evaluation.sheet.groups],
  )

  const validate = (submit: boolean): boolean => {
    const next: Record<string, string> = {}
    criteria.forEach((c) => {
      const v = scores[c.criteriaPublicId]?.trim() ?? ''
      if (v === '') {
        if (submit) next[c.criteriaPublicId] = 'Bắt buộc'
      } else if (!SCORE_REGEX.test(v)) {
        next[c.criteriaPublicId] = '0–10, 1 số lẻ'
      }
    })
    setErrors(next)
    const missingComment = submit && !comment.trim()
    setCommentError(missingComment ? 'Vui lòng nhập nhận xét đánh giá đồ án trước khi gửi điểm' : null)
    return Object.keys(next).length === 0 && !missingComment
  }

  const save = (submit: boolean) => {
    saveMutation.mutate(
      {
        criteriaScores: criteria.map((c) => {
          const v = scores[c.criteriaPublicId]?.trim()
          return { criteriaPublicId: c.criteriaPublicId, score: v ? Number(v) : null }
        }),
        generalComment: comment.trim() || null,
        submit,
      },
      { onSettled: () => setConfirmOpen(false) },
    )
  }

  const reference = outlierReference(scoreBoard)
  const deviation = reference ? Math.abs(total - reference.avg) : 0
  const isOutlier = reference !== null && deviation >= OUTLIER_DEVIATION

  return (
    <>
      <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between gap-3 shrink-0">
        <h3 className="text-[13.5px] font-black uppercase text-[#0D47A1] tracking-wide">
          RUBRIC ĐÁNH GIÁ ĐỒ ÁN TỐT NGHIỆP DÀNH CHO THÀNH VIÊN HỘI ĐỒNG
        </h3>
        <button
          type="button"
          disabled={!item.reportFileUrl}
          onClick={() => item.reportFileUrl && window.open(item.reportFileUrl, '_blank', 'noopener')}
          title={item.reportFileUrl ? 'Mở báo cáo toàn văn của sinh viên' : 'Sinh viên chưa có báo cáo Final'}
          className="h-8.5 px-3 rounded-xl border border-slate-300 hover:bg-slate-50 text-slate-700 text-xs font-bold cursor-pointer inline-flex items-center gap-1.5 shrink-0 disabled:opacity-50 disabled:cursor-not-allowed"
        >
          <FileText className="w-4 h-4 text-[#1565C0]" />
          <span>Báo cáo sinh viên</span>
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-6 space-y-5">
        {locked && (
          <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-amber-800 text-xs font-medium flex items-start gap-2">
            <Lock className="w-4 h-4 shrink-0 mt-0.5" />
            <span>
              {!evaluation.editable
                ? 'Ca bảo vệ đã được chốt, sinh viên đã hoàn tất bảo vệ hoặc không còn ở trạng thái được Hội đồng chấm điểm – phiếu chỉ xem.'
                : evaluation.gradingStartAt
                  ? `Chưa đến giờ bắt đầu ca bảo vệ – cả ca mở chấm từ ${formatDate(evaluation.gradingStartAt, 'full')} đến khi Chủ tịch / Thư ký hoàn tất bảo vệ.`
                  : 'Sinh viên chưa thuộc ca bảo vệ nào – chưa thể chấm điểm.'}
            </span>
          </div>
        )}

        <div className="space-y-1.5 text-xs text-slate-700 leading-relaxed border-b border-slate-100 pb-4">
          <div>
            <b>Họ và tên cán bộ chấm:</b> {board.myName} ({ROLE_LABEL[board.myRole]})
          </div>
          <div>
            <b>Đơn vị công tác:</b> {board.majorName} – Trường Đại học Thủy lợi
          </div>
          <div>
            <b>Họ và tên sinh viên:</b> <span className="font-bold text-slate-900">{item.studentName}</span>
          </div>
          <div className="flex flex-wrap gap-x-4 gap-y-1">
            <div>
              <b>Mã sinh viên:</b> <span className="font-mono">{item.studentCode}</span>
            </div>
            <div>
              <b>Ngành học:</b> {board.majorName}
            </div>
            <div>
              <b>Lớp:</b> {item.className || '—'}
            </div>
          </div>
          <div>
            <b>Tên đề tài:</b> <span className="font-bold text-slate-900">{item.topicName || '—'}</span>
          </div>
        </div>

        <div className="space-y-1.5">
          <label className="block text-xs font-bold text-slate-900">
            Nhận xét: <span className="text-rose-600 font-extrabold">*</span>
          </label>
          <div className="text-[11.5px] text-slate-400 italic">
            Nêu rõ ưu, nhược điểm và những nội dung cần chỉnh sửa trong đồ án, câu hỏi (nếu có).
          </div>
          <textarea
            rows={3}
            disabled={locked}
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            className={`w-full p-3 rounded-xl border text-xs text-slate-800 outline-none focus:border-[#1565C0] bg-white disabled:bg-slate-50 ${
              commentError ? 'border-[#DC2626]' : 'border-slate-300'
            }`}
          />
          {commentError && <p className="text-xs font-bold text-[#DC2626]">{commentError}</p>}
        </div>

        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <div className="font-bold text-xs text-slate-900">
              Bảng tiêu chí đánh giá <span className="text-rose-600 font-extrabold">*</span>
            </div>
            <div className="text-[11.5px] text-slate-400">Nhập điểm đánh giá theo thang 10</div>
          </div>
          <RubricScoreTable
            groups={rubricGroups}
            values={scores}
            onChange={(id, value) => setScores((prev) => ({ ...prev, [id]: value }))}
            disabled={locked}
            errors={errors}
            total={hasAnyScore ? total : null}
          />
        </div>
      </div>

      <div className="px-6 py-3.5 border-t border-slate-200 flex items-center justify-between gap-4 shrink-0">
        <div>
          {evaluation.sheet.status && (
            <div className="text-[11px] text-slate-500">
              {evaluation.sheet.status === 'SUBMITTED'
                ? `Đã gửi chính thức${evaluation.sheet.submittedAt ? ` lúc ${formatDate(evaluation.sheet.submittedAt, 'full')}` : ''}`
                : 'Đang lưu nháp'}
            </div>
          )}
          <RubricSheetExportActions
            className="mt-2"
            download={() => defenseEvaluationService.exportCouncilEvaluation(evaluation.defenseAssignmentPublicId)}
            savedFileUrl={evaluation.sheet.sheetFileUrl}
            savedFileName={evaluation.sheet.sheetFileName}
          />
        </div>
        {!locked && (
          <div className="flex items-center gap-2.5">
            {/* Phiếu đã nộp không quay về nháp, chỉ nộp lại */}
            {evaluation.sheet.status !== 'SUBMITTED' && (
              <button
                type="button"
                disabled={saveMutation.isPending}
                onClick={() => validate(false) && save(false)}
                className="h-10 px-4 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 text-xs font-bold cursor-pointer inline-flex items-center gap-1.5 disabled:opacity-60"
              >
                <Save className="w-4 h-4 text-slate-500" />
                <span>{saveMutation.isPending ? 'Đang lưu...' : 'Lưu nháp'}</span>
              </button>
            )}
            <button
              type="button"
              disabled={saveMutation.isPending}
              onClick={() => validate(true) && setConfirmOpen(true)}
              className="h-10 px-5 rounded-xl bg-[#1565C0] hover:bg-[#0D47A1] text-white text-xs font-bold cursor-pointer inline-flex items-center gap-2 disabled:opacity-60"
            >
              <CheckCircle2 className="w-4 h-4" />
              <span>Lưu & Gửi điểm chính thức</span>
            </button>
          </div>
        )}
      </div>

      <Dialog open={confirmOpen} onOpenChange={setConfirmOpen}>
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle className="text-base font-bold text-slate-900">Xác nhận gửi điểm bảo vệ</DialogTitle>
          </DialogHeader>
          <div className="text-xs text-slate-600 space-y-2.5">
            <div className="p-3 bg-slate-50 rounded-xl border border-slate-200 space-y-2">
              <div className="flex justify-between">
                <span className="font-semibold">Sinh viên:</span>
                <b className="text-slate-900">
                  {item.studentName} ({item.studentCode})
                </b>
              </div>
              <div className="flex justify-between">
                <span className="font-semibold">Hội đồng bảo vệ:</span>
                <b className="text-slate-800">
                  {board.councilName} · {ROLE_LABEL[board.myRole]}
                </b>
              </div>
              <div className="flex justify-between items-center">
                <span className="font-semibold">Điểm bạn chấm:</span>
                <span className="text-xl font-black text-[#1565C0]">
                  {total.toFixed(1)} <span className="text-xs text-slate-400">/ 10</span>
                </span>
              </div>
              {reference && (
                <div className="flex justify-between text-slate-500">
                  <span>{reference.title}:</span>
                  <b className="text-slate-700">{reference.avg.toFixed(1)} điểm</b>
                </div>
              )}
            </div>
            {isOutlier && reference && (
              <div className="p-3 rounded-xl bg-amber-50 border border-amber-300 text-amber-900 flex gap-2">
                <AlertTriangle className="w-4 h-4 shrink-0 text-amber-600 mt-0.5" />
                <span>
                  Điểm bạn chấm (<b>{total.toFixed(1)}</b>) lệch <b>{deviation.toFixed(1)} điểm</b> so với{' '}
                  {reference.title.toLowerCase()} (<b>{reference.avg.toFixed(1)}</b>). Điểm lệch từ 1,5 trở lên chỉ bị
                  cảnh báo và vẫn được tính vào điểm trung bình (QĐ 1305 – Điều 9). Hãy kiểm tra lại trước khi gửi.
                </span>
              </div>
            )}
            <p className="text-[11px] text-slate-500 italic">
              Điểm được tổng hợp tự động vào bảng điểm chung của Hội đồng. Trong thời gian tổ chức bảo vệ bạn vẫn có
              thể sửa và gửi lại.
            </p>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setConfirmOpen(false)} disabled={saveMutation.isPending}>
              Xem lại
            </Button>
            <Button
              size="sm"
              onClick={() => save(true)}
              disabled={saveMutation.isPending}
              className="bg-[#1565C0] hover:bg-[#0D47A1] text-white"
            >
              {saveMutation.isPending ? 'Đang gửi...' : 'Xác nhận gửi điểm'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  )
}

export default DefenseGradingPanel
