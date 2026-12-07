import React, { useState } from 'react';
import {
  Calendar,
  History,
  IndianRupee,
  MapPin,
  Scale,
  SlidersHorizontal,
  Users,
} from 'lucide-react';
import { AppUpdateSettingsCard } from '../components/AppSettingsDialog';
import { AdminHistoryTab } from './AdminHistoryTab';
import { AdminEmployeeTab, AdminLocationTab } from './AdminLocationAndEmployeeTabs';
import {
  AdminLeaveAdjustmentTab,
  AdminMonthlyQuotaTab,
  AdminSalaryProfileTab,
} from './AdminRulesTabs';
import { AdminShortfallTab } from './AdminShortfallTab';

enum AdminSubTab {
  LOCATIONS = 'LOCATIONS',
  STAFF = 'STAFF',
  HISTORY = 'HISTORY',
  SHORTFALL = 'SHORTFALL',
  LEAVE = 'LEAVE',
  SALARY = 'SALARY',
  RULES = 'RULES',
}

const SUB_TABS: Array<{ id: AdminSubTab; label: string; icon: React.ReactNode }> = [
  { id: AdminSubTab.LOCATIONS, label: 'Sites', icon: <MapPin className="w-3.5 h-3.5" /> },
  { id: AdminSubTab.STAFF, label: 'Staff', icon: <Users className="w-3.5 h-3.5" /> },
  { id: AdminSubTab.HISTORY, label: 'History', icon: <History className="w-3.5 h-3.5" /> },
  {
    id: AdminSubTab.SHORTFALL,
    label: 'Shortfall',
    icon: <SlidersHorizontal className="w-3.5 h-3.5" />,
  },
  { id: AdminSubTab.LEAVE, label: 'Leave', icon: <Scale className="w-3.5 h-3.5" /> },
  { id: AdminSubTab.SALARY, label: 'Salary', icon: <IndianRupee className="w-3.5 h-3.5" /> },
  { id: AdminSubTab.RULES, label: 'Quotas', icon: <Calendar className="w-3.5 h-3.5" /> },
];

export const AdminControlsScreen: React.FC = () => {
  const [subTab, setSubTab] = useState<AdminSubTab>(AdminSubTab.SHORTFALL);

  return (
    <div className="space-y-4">
      <div className="bg-white border border-slate-200 rounded-2xl p-3 shadow-xs space-y-3">
        <div className="flex flex-wrap gap-1.5">
          {SUB_TABS.map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setSubTab(t.id)}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-xs font-semibold cursor-pointer whitespace-nowrap transition-colors ${
                subTab === t.id
                  ? 'bg-teal-700 text-white border-teal-700'
                  : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
              }`}
            >
              {t.icon}
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {subTab === AdminSubTab.LOCATIONS && <AdminLocationTab />}
      {subTab === AdminSubTab.STAFF && <AdminEmployeeTab />}
      {subTab === AdminSubTab.HISTORY && <AdminHistoryTab />}
      {subTab === AdminSubTab.SHORTFALL && <AdminShortfallTab />}
      {subTab === AdminSubTab.LEAVE && <AdminLeaveAdjustmentTab />}
      {subTab === AdminSubTab.SALARY && <AdminSalaryProfileTab />}
      {subTab === AdminSubTab.RULES && <AdminMonthlyQuotaTab />}

      <AppUpdateSettingsCard />
    </div>
  );
};
