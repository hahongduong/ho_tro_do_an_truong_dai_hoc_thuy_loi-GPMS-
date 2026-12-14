export type TopicTitleChangeStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

export interface TopicTitleHistoryResponse {
  publicId: string
  topicPublicId: string
  studentPublicId: string
  studentCode: string
  studentName: string
  oldName: string | null // null nếu là chốt tên lần đầu
  newName: string
  status: TopicTitleChangeStatus
  statusDescription: string
  requestedAt: string
  reviewedAt: string | null
  reviewerPublicId: string | null
  reviewerName: string | null
  canReview: boolean // Chỉ true khi là GVHD chính
}

export interface TopicTitleReviewRequest {
  decision: 'APPROVED' | 'REJECTED'
}

export interface TopicTitleFilterParams {
  semesterId?: string
  status?: TopicTitleChangeStatus
}

export type TopicDeadlineDisplayStatus =
  | 'NOT_CONFIGURED'
  | 'NOT_STARTED'
  | 'OPEN'
  | 'EXTENDED'
  | 'CLOSED'

export interface TopicDeadlineInfo {
  status: TopicDeadlineDisplayStatus
  label: string
  canTeacherReview: boolean
  startDate: string | null
  endDate: string | null
}

export interface DeadlineMilestone {
  deadlineId?: string
  code?: string | null
  templateCode?: string | null
  name?: string | null
  startDate?: string | null
  endDate?: string | null
  status?: string | null
  active?: boolean | null
}

export interface RawDeadlinesGroupedResponse {
  giaoNhanDeadlines?: DeadlineMilestone[] | null
  thucHienDeadlines?: DeadlineMilestone[] | null
  danhGiaDeadlines?: DeadlineMilestone[] | null
  stage1?: DeadlineMilestone[] | null
  stage2?: DeadlineMilestone[] | null
  stage3?: DeadlineMilestone[] | null
}

export type TopicProposalApprovalStatus = 'pending' | 'approved' | 'rejected'

/** 'UNSUBMITTED' = sinh viên chưa gửi tên đề tài nào; '' = Tất cả (mỗi sinh viên một dòng) */
export type TopicProposalTabStatus = TopicTitleChangeStatus | 'UNSUBMITTED' | ''

/** Dòng của sinh viên mình hướng dẫn nhưng chưa gửi yêu cầu tên đề tài nào */
export interface TopicProposalNoRequestRow {
  kind: 'NO_REQUEST'
  topicPublicId: string
  studentPublicId: string
  studentCode: string
  studentName: string
  /** Tên đề tài hiện tại của đề tài (nếu đã có từ trước), null = chưa có tên */
  currentTopicName: string | null
}

/** Một dòng trong bảng: đơn tên đề tài, hoặc sinh viên chưa gửi đơn */
export type TopicProposalRow = TopicTitleHistoryResponse | TopicProposalNoRequestRow

export function isNoRequestRow(row: TopicProposalRow): row is TopicProposalNoRequestRow {
  return 'kind' in row && row.kind === 'NO_REQUEST'
}

export interface TopicProposalCounts {
  pending: number
  approved: number
  rejected: number
  /** Số sinh viên chưa gửi tên đề tài */
  unsubmitted: number
  /** Số sinh viên (tab Tất cả) */
  all: number
}

// Giữ lại TopicProposalItem để tương thích với các type import nội bộ khác (nếu có)
export interface TopicProposalItem {
  id: string
  mssv: string
  name: string
  major: string
  topic: string
  oldTopic: string
  isRename: boolean
  submittedDate: string
  academicYear: string
  semester: string
  status: TopicProposalApprovalStatus
  approvedAt?: string
  rejectedAt?: string
  rejectReason?: string
  description: string
}
