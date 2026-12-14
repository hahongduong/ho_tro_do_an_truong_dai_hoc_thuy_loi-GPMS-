/** Khớp enum StudentTimelineStage bên BE */
export type StudentTimelineStageCode =
  | 'ADVISOR_REGISTRATION'
  | 'OUTLINE'
  | 'THESIS'
  | 'REVIEW'
  | 'DEFENSE'

/** Khớp StudentTimelineStageResponse bên BE */
export interface StudentTimelineStage {
  code: StudentTimelineStageCode
  title: string
  /** LocalDateTime 'yyyy-MM-ddTHH:mm:ss', null nếu chưa thiết lập */
  startDate: string | null
  endDate: string | null
}

/** Khớp StudentTimelineResponse bên BE */
export interface StudentTimeline {
  semesterId: string | null
  semesterName: string | null
  /** Vị trí giai đoạn hiện tại trong `stages` (từ 0), BE tính theo thời gian */
  currentStageIndex: number
  stages: StudentTimelineStage[]
}
