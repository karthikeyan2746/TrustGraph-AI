import { useEffect, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { Activity, Bell, Briefcase, ClipboardList, Cpu, FileText, History, LayoutDashboard, LogOut, Menu, Network, Send, Settings2, Shield, ShieldCheck, SlidersHorizontal, UserCircle, Users, UsersRound, Wallet, X, Receipt, Server, Gauge } from 'lucide-react';
import { useAuth } from '../context/AuthContext.jsx';
import { api } from '../services/api.js';
import { Badge } from '../components/ui.jsx';
import { humanize } from '../utils/format.js';

const NAV = {
  CUSTOMER: [
    { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard }, { to: '/wallet', label: 'Wallet', icon: Wallet }, { to: '/send', label: 'Send Money', icon: Send },
    { to: '/beneficiaries', label: 'Beneficiaries', icon: UsersRound }, { to: '/transactions', label: 'Transactions', icon: Receipt }, { to: '/notifications', label: 'Notifications', icon: Bell },
    { to: '/security', label: 'Security Centre', icon: ShieldCheck }, { to: '/profile', label: 'Profile', icon: UserCircle },
  ],
  FRAUD_ANALYST: [
    { to: '/analyst', label: 'Dashboard', icon: LayoutDashboard, end: true }, { to: '/analyst/investigation', label: 'Investigation', icon: Briefcase }, { to: '/analyst/network', label: 'Account Network', icon: Network },
    { to: '/analyst/beneficiaries', label: 'Beneficiary Intel', icon: Shield }, { to: '/analyst/cases', label: 'Case Management', icon: ClipboardList }, { to: '/analyst/history', label: 'History', icon: History },
    { to: '/profile', label: 'Profile', icon: UserCircle },
  ],
  ADMIN: [
    { to: '/admin', label: 'Dashboard', icon: LayoutDashboard, end: true }, { to: '/admin/customers', label: 'Customers', icon: Users }, { to: '/admin/analysts', label: 'Fraud Analysts', icon: UsersRound },
    { to: '/admin/risk-config', label: 'Risk Configuration', icon: SlidersHorizontal }, { to: '/admin/rules', label: 'Fraud Rules', icon: Settings2 }, { to: '/admin/model', label: 'ML Model Analytics', icon: Cpu },
    { to: '/admin/system', label: 'System Monitoring', icon: Server }, { to: '/admin/audit', label: 'Audit Logs', icon: FileText }, { to: '/profile', label: 'Profile', icon: UserCircle },
  ],
};

export default function AppLayout() {
  const { user, logout } = useAuth();
  const nav = useNavigate();
  const [open, setOpen] = useState(false);
  const [alerts, setAlerts] = useState(0);

  useEffect(() => {
    if (user.role !== 'CUSTOMER') return undefined;
    const load = () => api.get('/api/security/overview').then((o) => setAlerts(o.unacknowledgedAlerts)).catch(() => {});
    load();
    const t = setInterval(load, 30000);
    return () => clearInterval(t);
  }, [user.role]);

  const items = NAV[user.role] || [];
  const side = (
    <nav className="flex h-full flex-col" aria-label="Main navigation">
      <div className="flex items-center gap-2 px-5 py-5"><ShieldCheck className="text-brand-400" size={26} /><div><p className="font-semibold leading-none text-white">TrustGraph AI</p><p className="mt-1 text-[10px] uppercase tracking-widest text-slate-500">Fraud prevention</p></div></div>
      <ul className="flex-1 space-y-0.5 px-3">
        {items.map((i) => (
          <li key={i.to}>
            <NavLink to={i.to} end={i.end} onClick={() => setOpen(false)}
              className={({ isActive }) => `flex items-center gap-3 rounded-lg px-3 py-2 text-sm transition ${isActive ? 'bg-brand-500/15 text-brand-400' : 'text-slate-400 hover:bg-ink-800 hover:text-slate-100'}`}>
              <i.icon size={18} />{i.label}
              {i.to === '/notifications' && alerts > 0 && <span className="ml-auto rounded-full bg-red-500 px-1.5 text-[10px] font-semibold text-white">{alerts}</span>}
            </NavLink>
          </li>
        ))}
      </ul>
      <p className="m-3 rounded-lg border border-ink-700 p-3 text-[11px] leading-relaxed text-slate-500">Demo system. AI trained on synthetic data. All money is simulated.</p>
    </nav>
  );

  return (
    <div className="flex h-full">
      <aside className="hidden w-64 shrink-0 border-r border-ink-700 bg-ink-900 lg:block">{side}</aside>
      {open && (
        <div className="fixed inset-0 z-40 lg:hidden"><div className="absolute inset-0 bg-black/60" onClick={() => setOpen(false)} />
          <aside className="absolute left-0 top-0 h-full w-64 border-r border-ink-700 bg-ink-900">
            <button className="absolute right-3 top-4 text-slate-400" onClick={() => setOpen(false)} aria-label="Close menu"><X size={20} /></button>{side}
          </aside></div>
      )}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex h-14 items-center justify-between border-b border-ink-700 bg-ink-900/80 px-4 backdrop-blur">
          <button className="btn-ghost px-2 lg:hidden" onClick={() => setOpen(true)} aria-label="Open menu"><Menu size={20} /></button>
          <div className="hidden items-center gap-2 text-xs text-slate-500 lg:flex"><Activity size={14} className="text-brand-400" />Protect every transaction. Detect every threat. Build financial trust.</div>
          <div className="flex items-center gap-3">
            {user.role === 'CUSTOMER' && <button className="btn-ghost relative px-2" onClick={() => nav('/notifications')} aria-label="Notifications"><Bell size={18} />{alerts > 0 && <span className="absolute right-0.5 top-0.5 h-2 w-2 rounded-full bg-red-500" />}</button>}
            <div className="text-right"><p className="text-sm font-medium leading-none text-white">{user.fullName}</p><div className="mt-1"><Badge tone="blue">{humanize(user.role)}</Badge></div></div>
            <button className="btn-secondary px-3" onClick={async () => { await logout(); nav('/login'); }}><LogOut size={16} /><span className="hidden sm:inline">Sign out</span></button>
          </div>
        </header>
        <main className="flex-1 overflow-y-auto p-4 lg:p-8"><div className="mx-auto max-w-7xl"><Outlet /></div></main>
      </div>
    </div>
  );
}
