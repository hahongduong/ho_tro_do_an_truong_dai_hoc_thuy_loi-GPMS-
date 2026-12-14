import React from 'react'
import type { CouncilStudentExaminer } from '../types'

function examinerName(student: CouncilStudentExaminer, order: number): string {
  return student.examiners.find((e) => e.examinerOrder === order)?.fullName ?? '—'
}

/** Tab Thành viên: danh sách sinh viên bảo vệ tại Hội đồng (kèm GVHD và 2 GVPB) */
export const CouncilStudentsTable: React.FC<{ students: CouncilStudentExaminer[] }> = ({ students }) => (
  <div className="bg-white border border-slate-200/90 rounded-2xl shadow-xs overflow-hidden">
    <div className="px-5 py-3.5 border-b border-slate-100 bg-slate-50/70">
      <h3 className="text-[14.5px] font-extrabold text-slate-900">
        Danh sách sinh viên ({students.length} SV)
      </h3>
    </div>
    <div className="overflow-x-auto">
      <table className="w-full text-left text-xs border-collapse">
        <thead className="bg-slate-100 text-slate-700 text-[11px] font-bold uppercase tracking-wider border-b border-slate-200">
          <tr>
            <th className="py-3 px-4 w-12 text-center">STT</th>
            <th className="py-3 px-4 min-w-[100px]">MSSV</th>
            <th className="py-3 px-4 min-w-[150px]">Họ tên</th>
            <th className="py-3 px-4 min-w-[80px]">Lớp</th>
            <th className="py-3 px-4 min-w-[220px]">Đề tài</th>
            <th className="py-3 px-4 min-w-[140px]">GVHD</th>
            <th className="py-3 px-4 min-w-[140px]">GVPB 1</th>
            <th className="py-3 px-4 min-w-[140px]">GVPB 2</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100">
          {students.length === 0 && (
            <tr>
              <td colSpan={8} className="py-10 text-center text-slate-400">
                Hội đồng chưa có sinh viên.
              </td>
            </tr>
          )}
          {students.map((student, index) => (
            <tr key={student.defenseAssignmentPublicId} className="hover:bg-slate-50/70 transition">
              <td className="py-3 px-4 text-center font-bold text-slate-400">{index + 1}</td>
              <td className="py-3 px-4 font-mono text-slate-600">{student.studentCode}</td>
              <td className="py-3 px-4 font-bold text-slate-900">{student.studentName}</td>
              <td className="py-3 px-4 text-slate-700">{student.className || '—'}</td>
              <td className="py-3 px-4 text-slate-700 leading-relaxed">{student.topicName || '—'}</td>
              <td className="py-3 px-4 text-slate-700">
                <div>{student.supervisorName || '—'}</div>
                {student.coSupervisorName && (
                  <div className="text-[11px] text-slate-500">Đồng HD: {student.coSupervisorName}</div>
                )}
              </td>
              <td className="py-3 px-4 text-slate-700">{examinerName(student, 1)}</td>
              <td className="py-3 px-4 text-slate-700">{examinerName(student, 2)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  </div>
)

export default CouncilStudentsTable
