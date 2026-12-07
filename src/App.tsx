import React, { useState } from 'react';
import {
  CalendarCheck,
  Clock,
  IndianRupee,
  MessageSquare,
  Radio,
  Shield,
  SlidersHorizontal,
} from 'lucide-react';
import { AppProfileAboutModal } from './components/AppSettingsDialog';
import { AppProvider, useApp } from './context/AppContext';
import { AdminControlsScreen } from './screens/AdminControlsScreen';
import { CommunityScreen } from './screens/CommunityScreen';
import { LiveMonitorScreen } from './screens/LiveMonitorScreen';
import { LoginScreen } from './screens/LoginScreen';
import { MonthlySummaryScreen } from './screens/MonthlySummaryScreen';
import { PayrollReportScreen } from './screens/PayrollReportScreen';
import { PunchClockScreen } from './screens/PunchClockScreen';
import { AppTab, isEmployeeAdmin, RealtimeStatus } from './types/attendance';

const AppShell: React.FC = () => {
  const { state, communityUnreadCount, selectTab } = useApp();
  const [showProfileModal, setShowProfileModal] = useState(false);

  if (!state.authChecked) {
    return (
      <div className="min-h-screen flex flex-col items-center justify-center bg-slate-50 gap-3">
        <img
          src="/assets/contai_marine_logo.jpg"
          alt="Contai Marine"
          className="w-14 h-14 rounded-2xl object-cover shadow-md border border-slate-200"
        />
        <div className="text-sm font-bold text-slate-800">CMFE Attendance</div>
        <div className="text-xs text-slate-500">Verifying Contai Marine session...</div>
      </div>
    );
  }

  if (!state.currentEmployee) {
    return <LoginScreen />;
  }

  const emp = state.currentEmployee;
  const isAdmin = isEmployeeAdmin(emp);

  const navItems: Array<{
    id: AppTab;
    label: string;
    icon: React.ReactNode;
    badge?: number;
  }> = [
    ...(isAdmin
      ? [
          {
            id: AppTab.MONITOR,
            label: 'Monitor',
            icon: <Radio className="w-4 h-4" />,
          },
        ]
      : []),
    {
      id: AppTab.PUNCH,
      label: 'Punch',
      icon: <Clock className="w-4 h-4" />,
    },
    {
      id: AppTab.COMMUNITY,
      label: 'Community',
      icon: <MessageSquare className="w-4 h-4" />,
      badge: communityUnreadCount,
    },
    {
      id: AppTab.MY_MONTH,
      label: 'Summary',
      icon: <CalendarCheck className="w-4 h-4" />,
    },
    ...(isAdmin
      ? [
          {
            id: AppTab.PAYROLL,
            label: 'Payroll',
            icon: <IndianRupee className="w-4 h-4" />,
          },
          {
            id: AppTab.ADMIN,
            label: 'Admin',
            icon: <SlidersHorizontal className="w-4 h-4" />,
          },
        ]
      : []),
  ];

  const realtimeDotCls =
    state.realtimeStatus === RealtimeStatus.LIVE
      ? 'bg-emerald-500'
      : state.realtimeStatus === RealtimeStatus.CONNECTING
        ? 'bg-amber-400'
        : 'bg-slate-300';

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      {/* Top App Bar */}
      <header className="sticky top-0 z-30 bg-white/95 backdrop-blur-md border-b border-slate-200">
        <div className="max-w-5xl mx-auto px-4 h-15 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2.5 min-w-0">
            <img
              src="/assets/contai_marine_logo.jpg"
              alt="Contai Marine"
              className="w-9 h-9 rounded-xl object-cover border border-slate-200 shrink-0"
            />
            <div className="min-w-0">
              <div className="flex items-center gap-1.5">
                <span className="text-sm font-extrabold tracking-tight text-slate-900">
                  CMFE
                </span>
                {isAdmin && (
                  <span
                    className={`w-2 h-2 rounded-full ${realtimeDotCls}`}
                    title={`Realtime: ${state.realtimeStatus}`}
                  />
                )}
              </div>
              <div className="text-[11px] text-slate-500 truncate">Contai Marine Attendance</div>
            </div>
          </div>

          <button
            type="button"
            onClick={() => setShowProfileModal(true)}
            className="inline-flex items-center gap-2 px-3 py-1.5 rounded-xl border border-slate-200 bg-slate-50 hover:bg-teal-50 hover:border-teal-200 transition-colors cursor-pointer max-w-[220px]"
          >
            <div className="w-6 h-6 rounded-full bg-teal-700 text-white text-[10px] font-bold flex items-center justify-center shrink-0">
              {emp.full_name
                .split(' ')
                .slice(0, 2)
                .map((s) => s[0])
                .join('')
                .toUpperCase()}
            </div>
            <div className="min-w-0 text-left">
              <div className="text-xs font-bold text-slate-900 truncate">{emp.full_name}</div>
              <div className="text-[10px] font-mono text-slate-500 truncate">
                {emp.employee_code}
              </div>
            </div>
            {isAdmin && <Shield className="w-3.5 h-3.5 text-teal-700 shrink-0" />}
          </button>
        </div>

        {/* Navigation Strip */}
        <nav className="border-t border-slate-100 bg-white">
          <div className="max-w-5xl mx-auto px-3 py-1.5 flex items-center gap-1 overflow-x-auto">
            {navItems.map((item) => {
              const active = state.activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => selectTab(item.id)}
                  className={`relative inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold transition-colors cursor-pointer whitespace-nowrap shrink-0 ${
                    active
                      ? 'bg-teal-700 text-white shadow-xs'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  {item.icon}
                  <span>{item.label}</span>
                  {item.badge !== undefined && item.badge > 0 && (
                    <span
                      className={`px-1.5 py-0.2 rounded-full text-[10px] font-mono font-bold ${
                        active ? 'bg-white text-teal-800' : 'bg-red-600 text-white'
                      }`}
                    >
                      {item.badge > 99 ? '99+' : item.badge}
                    </span>
                  )}
                </button>
              );
            })}
          </div>
        </nav>
      </header>

      {/* Main Content */}
      <main className="flex-1 max-w-5xl w-full mx-auto px-4 py-5">
        {state.activeTab === AppTab.MONITOR && isAdmin && <LiveMonitorScreen />}
        {state.activeTab === AppTab.PUNCH && <PunchClockScreen />}
        {state.activeTab === AppTab.COMMUNITY && <CommunityScreen />}
        {state.activeTab === AppTab.MY_MONTH && <MonthlySummaryScreen />}
        {state.activeTab === AppTab.PAYROLL && isAdmin && <PayrollReportScreen />}
        {state.activeTab === AppTab.ADMIN && isAdmin && <AdminControlsScreen />}
      </main>

      {showProfileModal && <AppProfileAboutModal onClose={() => setShowProfileModal(false)} />}
    </div>
  );
};

export function App() {
  return (
    <AppProvider>
      <AppShell />
    </AppProvider>
  );
}

export default App;
