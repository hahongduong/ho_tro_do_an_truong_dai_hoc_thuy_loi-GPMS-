import { describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import { RegistrationOverviewCard } from '@/features/registration_management/components/RegistrationOverviewCard'

const baseProps = {
  topic: 'Hệ thống quản lý đồ án tốt nghiệp',
  deadlineText: '01/11/2026 - 15/11/2026',
  countdownLabel: 'Còn 5 ngày 2 giờ',
  deadlineStatus: 'OPEN' as const,
  currentRegistration: null,
  hasAssignedMentor: true,
  isAssignmentLocked: true,
  isLatestRejected: false,
  isCurrentSemester: true,
  isDeadlineOpen: true,
  academicYears: ['2026-2027'],
  selectedAcademicYear: '2026-2027',
  termsOfYear: [
    {
      id: '1',
      publicId: 'sem-1',
      name: 'HK1 2026-2027',
      academicYear: '2026-2027',
      term: 'HK1',
      startDate: '2026-09-01',
      endDate: '2027-01-15',
      status: 'Đang diễn ra',
      statusCode: 'ONGOING' as const,
    },
  ],
  selectedSemesterPublicId: 'sem-1',
  onAcademicYearChange: vi.fn(),
  onSemesterChange: vi.fn(),
  onPrimaryAction: vi.fn(),
}

describe('RegistrationOverviewCard', () => {
  it('hiển thị Giảng viên hướng dẫn 1 là "Chưa có" và Giảng viên hướng dẫn 2 là "-" khi chưa có dữ liệu', () => {
    render(<RegistrationOverviewCard {...baseProps} mentor="" coMentor="" />)

    expect(screen.getByText('Giảng viên hướng dẫn 1')).toBeInTheDocument()
    expect(screen.getByText('Chưa có')).toBeInTheDocument()
    expect(screen.getByText('Giảng viên hướng dẫn 2')).toBeInTheDocument()
    expect(screen.getByText('-')).toBeInTheDocument()
  })

  it('hiển thị đúng tên GVHD chính và "-" khi không có GVHD phụ', () => {
    render(
      <RegistrationOverviewCard
        {...baseProps}
        mentor="TS. Trần Văn Bình"
        coMentor="   "
      />,
    )

    expect(screen.getByText('TS. Trần Văn Bình')).toBeInTheDocument()
    expect(screen.getByText('-')).toBeInTheDocument()
  })

  it('hiển thị đầy đủ tên GVHD 1 và GVHD 2 khi có cả hai', () => {
    render(
      <RegistrationOverviewCard
        {...baseProps}
        mentor="TS. Trần Văn Bình"
        coMentor="ThS. Lê Thị Hoa"
      />,
    )

    expect(screen.getByText('TS. Trần Văn Bình')).toBeInTheDocument()
    expect(screen.getByText('ThS. Lê Thị Hoa')).toBeInTheDocument()
    expect(screen.queryByText('-')).not.toBeInTheDocument()
  })

  it('bỏ tiêu đề Năm học / Học kỳ hiển thị ngoài và đặt Hạn đăng ký trong 1 ô cùng thời gian còn lại', () => {
    render(
      <RegistrationOverviewCard
        {...baseProps}
        mentor="TS. Trần Văn Bình"
        deadlineText="00:00 01/11/2026 – 23:59 15/11/2026"
        countdownLabel="Còn 2 giờ 30 phút"
      />,
    )

    expect(screen.getByRole('combobox', { name: 'Năm học' })).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: 'Học kỳ' })).toBeInTheDocument()
    expect(screen.queryByText('Năm học')).not.toBeInTheDocument()
    expect(screen.queryByText('Học kỳ')).not.toBeInTheDocument()
    expect(screen.getByText('Hạn đăng ký:')).toBeInTheDocument()
    expect(screen.getByText('00:00 01/11/2026 – 23:59 15/11/2026')).toBeInTheDocument()
    expect(screen.getByText('Còn 2 giờ 30 phút')).toBeInTheDocument()
  })
})
