import { describe, expect, it } from 'vitest'
import type { DefenseScoreBoard, DefenseScoreEntry } from '@/features/lecturer/defense_management/types'
import { mergeRealtimeBoard } from '@/features/lecturer/defense_management/utils/scoreBoardMerge'

const entry = (teacherName: string, extra: Partial<DefenseScoreEntry> = {}): DefenseScoreEntry => ({
  teacherName,
  status: 'SUBMITTED',
  ...extra,
})

const board = (extra: Partial<DefenseScoreBoard> = {}): DefenseScoreBoard => ({
  defenseAssignmentPublicId: 'a-1',
  version: 1,
  updatedAt: '2026-11-29T08:00:00',
  defenseStatus: 'SCHEDULED',
  advisor: null,
  coAdvisor: null,
  examiners: [],
  council: [],
  submittedCouncilCount: 1,
  councilScore: null,
  finalScore: null,
  result: null,
  hasDeviation: false,
  scoreHidden: true,
  ...extra,
})

describe('mergeRealtimeBoard', () => {
  it('giữ điểm và cờ "mine" của phiếu hội đồng khi bản tin chung ẩn điểm', () => {
    const current = board({ council: [entry('An', { role: 'COUNCIL_MEMBER', mine: true, score: 8 })] })
    const incoming = board({ version: 2, council: [entry('An', { role: 'COUNCIL_MEMBER' })] })

    const result = mergeRealtimeBoard(incoming, current)

    expect(result.board.council[0]).toMatchObject({ mine: true, score: 8 })
    expect(result.board.version).toBe(2)
    expect(result.ownScoreKept).toBe(true)
  })

  it('giữ cả điểm của chính mình ở mục GVHD và GVPB', () => {
    const current = board({
      advisor: entry('Bình', { mine: true, score: 7 }),
      examiners: [entry('Bình', { order: 1, mine: true, score: 6.5 })],
    })
    const incoming = board({ advisor: entry('Bình'), examiners: [entry('Bình', { order: 1 })] })

    const { board: merged } = mergeRealtimeBoard(incoming, current)

    expect(merged.advisor?.score).toBe(7)
    expect(merged.examiners[0].score).toBe(6.5)
  })

  it('không giữ điểm cũ khi phiếu đã quay về nháp', () => {
    const current = board({ council: [entry('An', { role: 'COUNCIL_MEMBER', mine: true, score: 8 })] })
    const incoming = board({ council: [entry('An', { role: 'COUNCIL_MEMBER', status: 'DRAFT' })] })

    const result = mergeRealtimeBoard(incoming, current)

    expect(result.board.council[0].score).toBeUndefined()
    expect(result.ownScoreKept).toBe(false)
  })

  it('không gán điểm cho phiếu của người khác', () => {
    const current = board({
      council: [entry('An', { role: 'COUNCIL_MEMBER', mine: true, score: 8 }), entry('Chi', { role: 'SECRETARY' })],
    })
    const incoming = board({
      council: [entry('An', { role: 'COUNCIL_MEMBER' }), entry('Chi', { role: 'SECRETARY' })],
    })

    const { board: merged } = mergeRealtimeBoard(incoming, current)

    expect(merged.council[1].score).toBeUndefined()
    expect(merged.council[1].mine).toBeUndefined()
  })

  it('bản đầy đủ thì lấy điểm mới từ bản tin', () => {
    const current = board({ council: [entry('An', { role: 'CHAIRPERSON', mine: true, score: 8 })] })
    const incoming = board({ scoreHidden: false, council: [entry('An', { role: 'CHAIRPERSON', score: 9 })] })

    const result = mergeRealtimeBoard(incoming, current)

    expect(result.board.council[0].score).toBe(9)
    expect(result.ownScoreKept).toBe(false)
  })

  it('chưa có dữ liệu đang giữ thì dùng nguyên bản tin', () => {
    const incoming = board()

    expect(mergeRealtimeBoard(incoming, undefined).board).toBe(incoming)
  })
})
