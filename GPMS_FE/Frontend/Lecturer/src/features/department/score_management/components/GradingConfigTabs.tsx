import { cn } from '@/shared/utils/cn'
import type { RubricRole } from '../types'
import { RUBRIC_ROLE_TABS } from '../utils/rubricHelpers'

interface GradingConfigTabsProps {
  value: RubricRole
  onChange: (role: RubricRole) => void
}

/** Thanh 3 tab rubric (Hướng dẫn / Phản biện / Hội đồng) */
export function GradingConfigTabs({ value, onChange }: GradingConfigTabsProps) {
  return (
    <div
      role="tablist"
      aria-label="Loại phiếu chấm"
      className="flex h-10 flex-1 items-stretch gap-1.5 rounded-xl border border-slate-200/90 bg-slate-100 p-1 text-[13px]"
    >
      {RUBRIC_ROLE_TABS.map((tab) => {
        const active = tab.role === value
        return (
          <button
            key={tab.role}
            type="button"
            role="tab"
            aria-selected={active}
            onClick={() => onChange(tab.role)}
            className={cn(
              'flex-1 cursor-pointer rounded-lg px-4 transition-all',
              active
                ? 'bg-white font-bold text-[#1565C0] shadow-xs ring-1 ring-blue-200/80'
                : 'bg-slate-200/85 font-medium text-slate-600 hover:bg-slate-300/75 hover:text-slate-900',
            )}
          >
            {tab.label}
          </button>
        )
      })}
    </div>
  )
}
