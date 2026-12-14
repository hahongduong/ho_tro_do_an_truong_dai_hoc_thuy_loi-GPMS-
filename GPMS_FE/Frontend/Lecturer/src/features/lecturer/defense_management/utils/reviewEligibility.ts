// Điểm đạt phản biện, khớp ScoreConstants.PASS_SCORE của BE
export const REVIEW_PASS_SCORE = 5.5

/**
 * Tổng điểm phiếu theo trọng số (%), làm tròn 1 chữ số HALF_UP giống BE.
 * Tính bằng số nguyên để mốc như 5.45 không bị sai số dấu phẩy động thành 5.4.
 */
export function weightedTotal(items: Array<{ score: number; weight: number }>): number {
  const sum = items.reduce(
    (total, item) => total + Math.round(item.score * 10) * Math.round(item.weight * 100),
    0,
  )
  return Math.floor((sum + 5000) / 10000) / 10
}

export function decisionByScore(total: number): 'APPROVED' | 'REJECTED' {
  return total >= REVIEW_PASS_SCORE ? 'APPROVED' : 'REJECTED'
}
