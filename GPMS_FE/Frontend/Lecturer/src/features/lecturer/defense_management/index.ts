// Public API của sub-feature: defense_management
// Không export pages: page được nạp bằng lazy() trong app/routes.
export * from './types'
export * from './services/examinerReview.service'
export * from './services/defenseSchedule.service'
export * from './hooks/useExaminerReview'
export * from './hooks/useDefenseSchedule'
export * from './services/defenseEvaluation.service'
export * from './hooks/useDefenseEvaluation'
export * from './components/RubricScoreTable'
// Bộ lọc Năm học / Học kỳ (dùng lại ở màn Thống kê giờ của tôi)
export { useDefenseSemesterFilter } from './hooks/useDefenseSemesterFilter'
export { DefenseSemesterFilter } from './components/DefenseSemesterFilter'
