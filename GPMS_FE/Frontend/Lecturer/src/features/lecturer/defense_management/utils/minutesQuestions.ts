import type { DefenseMinutesExaminerQuestion } from '../types'

const ANSWER_LABEL = 'Trả lời:'

function blockHeader(q: DefenseMinutesExaminerQuestion): string {
  return `GVPB ${q.examinerOrder} – ${q.examinerName}`
}

function questionBlock(q: DefenseMinutesExaminerQuestion): string {
  const lines = [blockHeader(q)]
  ;[q.question1, q.question2].forEach((question, index) => {
    if (question?.trim()) {
      lines.push(`Câu hỏi ${index + 1}: ${question.trim()}`, ANSWER_LABEL)
    }
  })
  return lines.join('\n')
}

/** Mẫu phần câu hỏi của biên bản từ câu hỏi các GVPB đã nộp phiếu */
export function buildExaminerQuestionsText(questions: DefenseMinutesExaminerQuestion[]): string {
  return questions.map(questionBlock).join('\n')
}

/** Nối thêm khối câu hỏi của GVPB chưa có trong nội dung; không đụng phần Thư ký đã viết */
export function appendMissingQuestions(
  content: string,
  questions: DefenseMinutesExaminerQuestion[],
): string {
  const missing = questions.filter((q) => !content.includes(blockHeader(q)))
  if (missing.length === 0) return content
  const added = buildExaminerQuestionsText(missing)
  return content.trim() ? `${content.trimEnd()}\n${added}` : added
}

/** true khi nội dung có dòng "Trả lời:" nhưng chưa câu nào được điền (kể cả điền ở dòng dưới) */
export function hasOnlyEmptyAnswers(content: string): boolean {
  const lines = content.split('\n').map((line) => line.trim())
  let answerCount = 0

  for (let i = 0; i < lines.length; i++) {
    if (!lines[i].startsWith(ANSWER_LABEL)) continue
    answerCount++
    if (lines[i].slice(ANSWER_LABEL.length).trim()) return false
    for (let j = i + 1; j < lines.length; j++) {
      if (/^(GVPB \d|Câu hỏi \d|Trả lời:)/.test(lines[j])) break
      if (lines[j]) return false
    }
  }

  return answerCount > 0
}
