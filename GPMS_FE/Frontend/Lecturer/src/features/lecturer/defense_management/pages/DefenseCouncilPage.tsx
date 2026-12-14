import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useLecturerBasePath } from '@/features/lecturer/layouts';
import {
  Layers,
  Crown,
  FileSignature,
  Users,
} from 'lucide-react';
import { DefenseSemesterFilter } from '../components/DefenseSemesterFilter';
import { useMyCouncils } from '../hooks/useExaminerReview';
import { useDefenseSemesterFilter } from '../hooks/useDefenseSemesterFilter';
import type { CouncilMemberRole } from '../types';
import { ProgressStatusBadge } from '../components/ProgressStatusBadge';
import { useNow } from '../hooks/useNow';
import {
  councilProgress,
  PROGRESS_ORDER,
  type ProgressGroup,
} from '../utils/progressStatus';

type StatusFilter = 'all' | ProgressGroup;

const STATUS_TABS: { value: StatusFilter; label: string }[] = [
  { value: 'all', label: 'Tất cả trạng thái' },
  { value: 'ongoing', label: 'Đang diễn ra' },
  { value: 'upcoming', label: 'Chưa bắt đầu' },
  { value: 'completed', label: 'Đã hoàn thành' },
];

interface CouncilItem {
  id: string;
  code: string;
  subTitle: string;
  schedule: string;
  room: string;
  role: 'Chủ tịch' | 'Thư ký' | 'Ủy viên';
  roleKey: CouncilMemberRole;
  studentCount: number;
  progress: ProgressGroup;
  sortKey: string;
}

function formatDate(iso: string): string {
  return iso.split('T')[0].split('-').reverse().join('/');
}

function formatTime(iso: string): string {
  return iso.slice(11, 16);
}

/** Cùng ngày: "13/12/2026 · 08:00 - 11:00"; khác ngày: "17:23 13/12/2026 - 17:00 17/12/2026" */
function formatSchedule(start: string | null, end: string | null): string {
  if (!start) return 'Chưa xếp lịch';
  if (!end) return `${formatTime(start)} ${formatDate(start)}`;
  if (start.slice(0, 10) === end.slice(0, 10)) {
    return `${formatDate(start)} · ${formatTime(start)} - ${formatTime(end)}`;
  }
  return `${formatTime(start)} ${formatDate(start)} - ${formatTime(end)} ${formatDate(end)}`;
}

export const DefenseCouncilPage: React.FC = () => {
  const navigate = useNavigate();
  const basePath = useLecturerBasePath();
  const semesterFilter = useDefenseSemesterFilter();
  const semesterId = semesterFilter.selectedSemesterId || undefined;

  const { data: serverCouncils, isPending: councilsLoading } = useMyCouncils(
    semesterId,
    !semesterFilter.semestersLoading,
  );

  const [roleFilter, setRoleFilter] = useState<'all' | 'Chủ tịch' | 'Thư ký' | 'Ủy viên'>('all');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('all');
  const now = useNow();

  // Danh sách hội đồng lấy hoàn toàn từ server; đang diễn ra lên đầu, rồi chưa bắt đầu, cuối cùng đã hoàn thành
  const councilList: CouncilItem[] = useMemo(
    () =>
      (serverCouncils ?? [])
        .map((sc): CouncilItem => ({
        id: sc.councilPublicId,
        code: sc.code,
        subTitle: sc.name,
        schedule: formatSchedule(sc.defenseStartTime, sc.defenseEndTime),
        room: sc.location || 'Chưa xếp phòng',
        role:
          sc.myRole === 'CHAIRPERSON' ? 'Chủ tịch' : sc.myRole === 'SECRETARY' ? 'Thư ký' : 'Ủy viên',
        roleKey: sc.myRole,
        studentCount: sc.studentCount,
        progress: councilProgress(sc, now),
        sortKey: sc.defenseStartTime ?? '9999',
      }))
        .sort(
          (a, b) =>
            PROGRESS_ORDER[a.progress] - PROGRESS_ORDER[b.progress] ||
            // Đã hoàn thành: gần nhất lên trước; còn lại: sớm nhất lên trước
            (a.progress === 'completed' ? b.sortKey.localeCompare(a.sortKey) : a.sortKey.localeCompare(b.sortKey)),
        ),
    [serverCouncils, now],
  );

  const countAll = councilList.length;
  const countChair = councilList.filter((c) => c.role === 'Chủ tịch').length;
  const countSecretary = councilList.filter((c) => c.role === 'Thư ký').length;
  const countMember = councilList.filter((c) => c.role === 'Ủy viên').length;

  const countByStatus = (s: StatusFilter) =>
    s === 'all' ? councilList.length : councilList.filter((c) => c.progress === s).length;

  const filteredCouncils = useMemo(
    () =>
      councilList.filter(
        (c) =>
          (roleFilter === 'all' || c.role === roleFilter) &&
          (statusFilter === 'all' || c.progress === statusFilter),
      ),
    [councilList, roleFilter, statusFilter],
  );

  return (
    <div className="w-full space-y-3">
      {/* Top Filter Pills Toolbar (đặt trực tiếp trên nền trang giống TBM) */}
      <div className="flex flex-col gap-2.5">
        <div className="flex items-center gap-2 flex-wrap">
          <DefenseSemesterFilter filter={semesterFilter} />

            {/* Tất cả */}
            <button
              type="button"
              onClick={() => setRoleFilter('all')}
              className={`h-9 px-3.5 rounded-xl text-xs font-bold transition flex items-center gap-1.5 cursor-pointer ${
                roleFilter === 'all'
                  ? 'bg-[#1565C0] text-white shadow-xs'
                  : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
              }`}
            >
              <Layers className="w-3.5 h-3.5" />
              <span>Tất cả</span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10.5px] font-extrabold ${
                  roleFilter === 'all' ? 'bg-white/20 text-white' : 'bg-slate-200 text-slate-700'
                }`}
              >
                {countAll}
              </span>
            </button>

            {/* Chủ tịch */}
            <button
              type="button"
              onClick={() => setRoleFilter('Chủ tịch')}
              className={`h-9 px-3.5 rounded-xl text-xs font-bold transition flex items-center gap-1.5 cursor-pointer border ${
                roleFilter === 'Chủ tịch'
                  ? 'bg-amber-600 border-amber-600 text-white shadow-xs'
                  : 'bg-amber-50/70 border-amber-200 text-amber-800 hover:bg-amber-100/70'
              }`}
            >
              <Crown className="w-3.5 h-3.5" />
              <span>Chủ tịch</span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10.5px] font-extrabold ${
                  roleFilter === 'Chủ tịch' ? 'bg-white/20 text-white' : 'bg-amber-200/80 text-amber-900'
                }`}
              >
                {countChair}
              </span>
            </button>

            {/* Thư ký */}
            <button
              type="button"
              onClick={() => setRoleFilter('Thư ký')}
              className={`h-9 px-3.5 rounded-xl text-xs font-bold transition flex items-center gap-1.5 cursor-pointer border ${
                roleFilter === 'Thư ký'
                  ? 'bg-purple-600 border-purple-600 text-white shadow-xs'
                  : 'bg-purple-50/70 border-purple-200 text-purple-800 hover:bg-purple-100/70'
              }`}
            >
              <FileSignature className="w-3.5 h-3.5" />
              <span>Thư ký</span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10.5px] font-extrabold ${
                  roleFilter === 'Thư ký' ? 'bg-white/20 text-white' : 'bg-purple-200/80 text-purple-900'
                }`}
              >
                {countSecretary}
              </span>
            </button>

            {/* Ủy viên */}
            <button
              type="button"
              onClick={() => setRoleFilter('Ủy viên')}
              className={`h-9 px-3.5 rounded-xl text-xs font-bold transition flex items-center gap-1.5 cursor-pointer border ${
                roleFilter === 'Ủy viên'
                  ? 'bg-sky-600 border-sky-600 text-white shadow-xs'
                  : 'bg-sky-50/70 border-sky-200 text-sky-800 hover:bg-sky-100/70'
              }`}
            >
              <Users className="w-3.5 h-3.5" />
              <span>Ủy viên</span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[10.5px] font-extrabold ${
                  roleFilter === 'Ủy viên' ? 'bg-white/20 text-white' : 'bg-sky-200/80 text-sky-900'
                }`}
              >
                {countMember}
              </span>
            </button>
          </div>

          {/* Lọc theo trạng thái Hội đồng */}
          <div
            role="tablist"
            aria-label="Lọc theo trạng thái"
            className="inline-flex flex-wrap gap-1.5 bg-slate-100 p-1 rounded-xl border border-slate-200/90 w-fit mt-1"
          >
            {STATUS_TABS.map((tab) => {
              const active = statusFilter === tab.value;
              return (
                <button
                  key={tab.value}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => setStatusFilter(tab.value)}
                  className={`h-8 px-3 rounded-lg text-[13px] transition cursor-pointer whitespace-nowrap ${
                    active
                      ? 'bg-white text-[#1565C0] font-bold shadow-xs ring-1 ring-blue-200/80'
                      : 'bg-slate-200/85 text-slate-600 hover:bg-slate-300/75 hover:text-slate-900 font-medium'
                  }`}
                >
                  {tab.label}
                  <span
                    className={`ml-1.5 px-1.5 py-0.5 rounded-full text-[11px] font-bold ${
                      active ? 'bg-[#E3F2FD] text-[#1565C0]' : 'bg-slate-300/80 text-slate-600'
                    }`}
                  >
                    {countByStatus(tab.value)}
                  </span>
                </button>
              );
            })}
          </div>
        </div>

      <div className="bg-white border border-slate-200/90 rounded-xl shadow-xs overflow-hidden">

        {/* Councils Table matching Image 5 */}
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs border-collapse">
            <thead className="bg-slate-100 text-slate-700 text-[11px] font-bold uppercase tracking-wider border-b border-slate-200">
              <tr>
                <th className="py-3 px-4 w-12 text-center">STT</th>
                <th className="py-3 px-4 min-w-[240px]">Hội đồng</th>
                <th className="py-3 px-4 min-w-[220px]">Thời gian & Địa điểm</th>
                <th className="py-3 px-4 min-w-[140px] text-center">Trạng thái</th>
                <th className="py-3 px-4 min-w-[120px] text-center">Vai trò</th>
                <th className="py-3 px-4 min-w-[120px]">Quy mô</th>
                <th className="py-3 px-4 min-w-[110px] text-center">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {filteredCouncils.length === 0 && (
                <tr>
                  <td colSpan={7} className="py-10 px-4 text-center text-slate-500 text-[12.5px]">
                    {councilsLoading
                      ? 'Đang tải danh sách hội đồng...'
                      : councilList.length > 0
                        ? 'Không có hội đồng nào phù hợp bộ lọc.'
                        : 'Bạn chưa được phân công vào hội đồng nào trong học kỳ này.'}
                  </td>
                </tr>
              )}
              {filteredCouncils.map((c, idx) => (
                <tr
                  key={c.id}
                  className={`hover:bg-slate-50/70 transition ${c.progress === 'completed' ? 'bg-slate-50/40' : ''}`}
                >
                  {/* STT */}
                  <td className="py-3.5 px-4 text-center font-bold text-slate-400">
                    {idx + 1}
                  </td>

                  {/* Hội đồng */}
                  <td className="py-3.5 px-4">
                    <div className="font-extrabold text-[#1565C0] text-[13px] line-clamp-2" title={c.subTitle}>
                      {c.subTitle}
                    </div>
                  </td>

                  {/* Thời gian & Địa điểm */}
                  <td className="py-3.5 px-4">
                    <div className="font-bold text-slate-800 text-[11.5px]">
                      {c.schedule}
                    </div>
                    <div className="text-slate-500 text-[11px] mt-0.5 truncate">
                      {c.room}
                    </div>
                  </td>

                  {/* Trạng thái */}
                  <td className="py-3.5 px-4 text-center">
                    <ProgressStatusBadge status={c.progress} />
                  </td>

                  {/* Vai trò */}
                  <td className="py-3.5 px-4 text-center">
                    <span
                      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${
                        c.role === 'Chủ tịch'
                          ? 'bg-amber-50 text-amber-800 border-amber-200'
                          : c.role === 'Thư ký'
                            ? 'bg-purple-50 text-purple-800 border-purple-200'
                            : 'bg-sky-50 text-sky-800 border-sky-200'
                      }`}
                    >
                      {c.role}
                    </span>
                  </td>

                  {/* Quy mô */}
                  <td className="py-3.5 px-4">
                    <div className="font-bold text-slate-900">{c.studentCount} sinh viên</div>
                  </td>

                  {/* Thao tác */}
                  <td className="py-3.5 px-4 text-center">
                    <button
                      type="button"
                      onClick={() => navigate(`${basePath}/defense/councils/${c.id}?tab=members`)}
                      className="h-8.5 px-3.5 rounded-xl bg-[#1565C0] hover:bg-[#0D47A1] text-white text-xs font-bold transition cursor-pointer shadow-2xs whitespace-nowrap"
                    >
                      Vào chi tiết
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
export default DefenseCouncilPage;
