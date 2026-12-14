import type { MyExaminerAssignment } from '../types'

export interface ReviewScheduleGroup {
  key: string
  date: string
  startTime: string
  endTime: string
  location: string
  students: MyExaminerAssignment[]
}

/** true khi còn được xếp / đổi lịch phản biện (đúng điều kiện BE kiểm tra) */
export function canSchedule(a: MyExaminerAssignment): boolean {
  return a.scheduleOpen && a.editable
}

export function scheduleBlockedReason(a: MyExaminerAssignment): string | null {
  if (!a.editable) return 'Đã xếp ca bảo vệ hoặc hoàn tất, không đổi được lịch'
  if (!a.scheduleOpen) return 'Ngoài khung thời gian xếp lịch'
  return null
}

/**
 * Gom sinh viên cùng ngày, giờ và địa điểm (không phân biệt hoa thường, giống quy tắc lịch chung của BE).
 * Nhóm sắp theo thời gian; sinh viên chưa có lịch trả riêng.
 */
export function groupReviewSchedules(assignments: MyExaminerAssignment[]): {
  groups: ReviewScheduleGroup[]
  unscheduled: MyExaminerAssignment[]
} {
  const groups = new Map<string, ReviewScheduleGroup>()
  const unscheduled: MyExaminerAssignment[] = []

  assignments.forEach((a) => {
    if (!a.reviewDate || !a.reviewStartTime) {
      unscheduled.push(a)
      return
    }
    const location = a.reviewLocation?.trim() ?? ''
    const endTime = a.reviewEndTime ?? ''
    const key = [a.reviewDate, a.reviewStartTime, endTime, location.toLowerCase()].join('|')
    const group = groups.get(key)
    if (group) {
      group.students.push(a)
    } else {
      groups.set(key, {
        key,
        date: a.reviewDate,
        startTime: a.reviewStartTime,
        endTime,
        location,
        students: [a],
      })
    }
  })

  return {
    groups: [...groups.values()].sort((x, y) => x.key.localeCompare(y.key)),
    unscheduled,
  }
}
