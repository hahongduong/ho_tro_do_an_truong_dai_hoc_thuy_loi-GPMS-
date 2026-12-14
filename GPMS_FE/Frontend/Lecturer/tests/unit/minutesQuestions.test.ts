import { describe, expect, it } from 'vitest'
import {
  appendMissingQuestions,
  buildExaminerQuestionsText,
  hasOnlyEmptyAnswers,
} from '@/features/lecturer/defense_management/utils/minutesQuestions'

const first = {
  examinerOrder: 1,
  examinerName: 'Trần Văn Minh',
  question1: 'Kiến trúc hệ thống?',
  question2: 'Cách kiểm thử?',
}
const second = { examinerOrder: 2, examinerName: 'Lê Minh Cường', question1: 'Bảo mật?', question2: null }

describe('minutesQuestions', () => {
  it('dựng mẫu câu hỏi theo từng GVPB, bỏ câu hỏi trống', () => {
    expect(buildExaminerQuestionsText([first, second])).toBe(
      [
        'GVPB 1 – Trần Văn Minh',
        'Câu hỏi 1: Kiến trúc hệ thống?',
        'Trả lời:',
        'Câu hỏi 2: Cách kiểm thử?',
        'Trả lời:',
        'GVPB 2 – Lê Minh Cường',
        'Câu hỏi 1: Bảo mật?',
        'Trả lời:',
      ].join('\n'),
    )
    expect(buildExaminerQuestionsText([])).toBe('')
  })

  it('chỉ chèn GVPB còn thiếu và giữ nguyên nội dung Thư ký đã viết', () => {
    const written = `${buildExaminerQuestionsText([first])} Sinh viên trả lời tốt`
    const merged = appendMissingQuestions(written, [first, second])

    expect(merged).toBe(`${written}\n${buildExaminerQuestionsText([second])}`)
    expect(appendMissingQuestions(merged, [first, second])).toBe(merged)
  })

  it('nhận biết khi chưa có câu trả lời nào, kể cả trả lời ở dòng dưới', () => {
    const template = buildExaminerQuestionsText([first, second])

    expect(hasOnlyEmptyAnswers(template)).toBe(true)
    expect(hasOnlyEmptyAnswers(template.replace('Trả lời:', 'Trả lời: Mô hình 3 lớp'))).toBe(false)
    expect(hasOnlyEmptyAnswers(template.replace('Trả lời:', 'Trả lời:\nMô hình 3 lớp'))).toBe(false)
    // Thư ký viết tự do, không theo mẫu thì không cảnh báo
    expect(hasOnlyEmptyAnswers('Sinh viên trả lời đúng các câu hỏi')).toBe(false)
  })
})
