import { z } from 'zod'

// Khung giờ chọn nhanh và kiểm tra dữ liệu dùng chung cho xếp lịch phản biện (từng sinh viên và lịch chung)
export const QUICK_TIME_SLOTS = [
  { start: '08:00', end: '08:45', label: '08:00 – 08:45' },
  { start: '09:00', end: '09:45', label: '09:00 – 09:45' },
  { start: '10:00', end: '10:45', label: '10:00 – 10:45' },
  { start: '11:00', end: '11:45', label: '11:00 – 11:45' },
  { start: '13:30', end: '14:15', label: '13:30 – 14:15' },
  { start: '14:30', end: '15:15', label: '14:30 – 15:15' },
  { start: '15:30', end: '16:15', label: '15:30 – 16:15' },
  { start: '16:30', end: '17:15', label: '16:30 – 17:15' },
]

export const createScheduleSchema = (minDate?: string, maxDate?: string) =>
  z
    .object({
      reviewDate: z.string().trim().min(1, 'Vui lòng chọn ngày phản biện'),
      reviewStartTime: z.string().trim().min(1, 'Vui lòng chọn giờ bắt đầu'),
      reviewEndTime: z.string().trim().min(1, 'Vui lòng chọn giờ kết thúc'),
      reviewLocation: z
        .string()
        .trim()
        .min(1, 'Vui lòng nhập địa điểm / phòng phản biện')
        .max(255, 'Địa điểm tối đa 255 ký tự'),
      reviewNote: z.string().optional(),
    })
    .refine(
      (val) => {
        if (!val.reviewDate) return true
        if (minDate && val.reviewDate < minDate) return false
        if (maxDate && val.reviewDate > maxDate) return false
        return true
      },
      {
        message:
          minDate && maxDate
            ? `Ngày phản biện phải trong khoảng từ ${minDate} đến ${maxDate}`
            : 'Ngày phản biện ngoài mốc quy định',
        path: ['reviewDate'],
      },
    )
    .refine(
      (val) => {
        if (!val.reviewStartTime || !val.reviewEndTime) return true
        return val.reviewStartTime < val.reviewEndTime
      },
      {
        message: 'Giờ bắt đầu phải trước giờ kết thúc',
        path: ['reviewEndTime'],
      },
    )
