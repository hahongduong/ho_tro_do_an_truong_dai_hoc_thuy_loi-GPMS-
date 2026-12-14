import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { RubricGradingPanel } from '@/features/lecturer/defense_management/components/RubricGradingPanel'
import type { MyExaminerAssignment } from '@/features/lecturer/defense_management/types'

vi.mock('@/features/auth', () => ({ useMyInfo: () => ({ data: { name: 'Nguyễn KTPM' } }) }))
vi.mock('@/features/lecturer/defense_management/hooks/useExaminerReview', () => ({
  useExaminerEvaluation: () => ({
    data: {
      examinerAssignmentPublicId: 'a',
      editable: false,
      gradingOpen: false,
      defenseEditing: false,
      decision: 'PENDING',
      question1: null,
      question2: null,
      sheet: { groups: [], status: null, generalComment: null, updatedAt: null },
    },
    isPending: false,
    isError: false,
  }),
  useSaveExaminerEvaluation: () => ({ mutate: vi.fn(), isPending: false }),
}))
vi.mock('@/features/lecturer/defense_management/components/RubricSheetExportActions', () => ({
  RubricSheetExportActions: () => null,
}))

const renderCard = (extra: Partial<MyExaminerAssignment>) =>
  render(
    <RubricGradingPanel
      assignment={
        {
          examinerAssignmentPublicId: 'a',
          examinerOrder: 1,
          councilCode: 'HD01',
          studentName: 'Nguyễn Văn An',
          studentCode: '2051060001',
          topicName: 'Ứng dụng AI',
          examinerOrganization: null,
          supervisorName: null,
          coSupervisorName: null,
          advisorScore: null,
          sheetStatus: 'SUBMITTED',
          plagiarismRate: null,
          coExaminer: null,
          reviewDate: null,
          reviewStartTime: null,
          reviewLocation: null,
          ...extra,
        } as MyExaminerAssignment
      }
    />,
  )

describe('RubricGradingPanel - thẻ GV hướng dẫn', () => {
  it('hiện dữ liệu hướng dẫn của đúng đề tài', () => {
    renderCard({
      supervisorName: 'Đỗ Cường',
      coSupervisorName: 'Lê Minh',
      advisorScore: 8,
      plagiarismRate: 12.5,
    })

    expect(screen.getByText('Đỗ Cường')).toBeInTheDocument()
    expect(screen.getByText('Đồng HD: Lê Minh')).toBeInTheDocument()
    expect(screen.getByText('8.0')).toBeInTheDocument()
    expect(screen.getByText('12.5%')).toBeInTheDocument()
  })

  it('hiện đúng đơn vị công tác của cán bộ phản biện', () => {
    renderCard({ examinerOrganization: 'Trường Đại học FPT' })

    expect(screen.getByText('Trường Đại học FPT')).toBeInTheDocument()
    expect(screen.queryByText(/Khoa Công nghệ Thông tin/)).not.toBeInTheDocument()
  })

  it('V7: chưa nộp phiếu thì không hiện điểm hướng dẫn, vẫn hiện tên và tỷ lệ trùng lặp', () => {
    renderCard({ sheetStatus: 'DRAFT', supervisorName: 'Đỗ Cường', advisorScore: 8, plagiarismRate: 12.5 })

    expect(screen.getByText('Hiện sau khi bạn nộp phiếu')).toBeInTheDocument()
    expect(screen.queryByText('8.0')).not.toBeInTheDocument()
    expect(screen.getByText('Đỗ Cường')).toBeInTheDocument()
    expect(screen.getByText('12.5%')).toBeInTheDocument()
  })

  it('không bịa số liệu khi chưa có dữ liệu, 0% vẫn là giá trị thật', () => {
    renderCard({ plagiarismRate: 0 })

    // Cả đơn vị công tác và GV hướng dẫn đều chưa có
    expect(screen.getAllByText('Chưa cập nhật')).toHaveLength(2)
    expect(screen.getByText('Chưa có')).toBeInTheDocument()
    expect(screen.getByText('0%')).toBeInTheDocument()
    expect(screen.queryByText('TS. Vũ Thị Lan')).not.toBeInTheDocument()
  })
})
