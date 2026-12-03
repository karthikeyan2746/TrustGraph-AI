import { useEffect } from 'react';
import { AlertTriangle, ChevronLeft, ChevronRight, Inbox, Loader2, X } from 'lucide-react';
import { humanize } from '../utils/format.js';

export const Spinner = ({ label = 'Loading...' }) => (
  <div className="flex items-center justify-center gap-2 py-16 text-slate-400" role="status"><Loader2 className="animate-spin" size={20} />{label}</div>
);
export const EmptyState = ({ title = 'Nothing here yet', hint, icon: Icon = Inbox }) => (
  <div className="flex flex-col items-center gap-2 py-14 text-center text-slate-400"><Icon size={32} className="text-slate-600" /><p className="font-medium text-slate-300">{title}</p>{hint && <p className="max-w-sm text-sm">{hint}</p>}</div>
);
export const ErrorState = ({ message, onRetry }) => (
  <div className="flex flex-col items-center gap-3 py-12 text-center"><AlertTriangle className="text-red-400" size={30} /><p className="text-sm text-slate-300">{message}</p>{onRetry && <button className="btn-secondary" onClick={onRetry}>Try again</button>}</div>
);
export const Loadable = ({ state, children, empty }) => {
  if (state.loading && !state.data) return <Spinner />;
  if (state.error) return <ErrorState message={state.error} onRetry={state.reload} />;
  if (empty && state.data && empty(state.data)) return empty.element;
  return children(state.data);
};

export const PageHeader = ({ title, subtitle, actions }) => (
  <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
    <div><h1 className="text-xl font-semibold text-white">{title}</h1>{subtitle && <p className="mt-1 text-sm text-slate-400">{subtitle}</p>}</div>
    <div className="flex gap-2">{actions}</div>
  </div>
);
export const Card = ({ title, action, children, className = '' }) => (
  <section className={`card ${className}`}>
    {(title || action) && <header className="flex items-center justify-between border-b border-ink-700 px-5 py-3"><h2 className="text-sm font-semibold text-slate-200">{title}</h2>{action}</header>}
    <div className="p-5">{children}</div>
  </section>
);
export const StatCard = ({ label, value, icon: Icon, tone = 'brand', hint }) => {
  const tones = { brand: 'text-brand-400 bg-brand-500/10', azure: 'text-azure-400 bg-azure-500/10', red: 'text-red-400 bg-red-500/10', amber: 'text-amber-400 bg-amber-500/10', slate: 'text-slate-300 bg-slate-500/10' };
  return (
    <div className="card flex items-center gap-4 p-5">
      {Icon && <div className={`rounded-lg p-3 ${tones[tone]}`}><Icon size={22} /></div>}
      <div className="min-w-0"><p className="text-xs uppercase tracking-wide text-slate-400">{label}</p><p className="truncate text-2xl font-semibold text-white">{value}</p>{hint && <p className="text-xs text-slate-500">{hint}</p>}</div>
    </div>
  );
};

const BADGE = {
  green: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30', amber: 'bg-amber-500/15 text-amber-300 border-amber-500/30', orange: 'bg-orange-500/15 text-orange-300 border-orange-500/30',
  red: 'bg-red-500/15 text-red-300 border-red-500/30', blue: 'bg-azure-500/15 text-azure-400 border-azure-500/30', slate: 'bg-slate-500/15 text-slate-300 border-slate-500/30',
};
export const Badge = ({ tone = 'slate', children }) => <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${BADGE[tone]}`}>{children}</span>;

const STATUS_TONE = { COMPLETED: 'green', ALLOWED: 'green', APPROVED: 'green', STEP_UP_VERIFIED: 'green', STEP_UP_REQUIRED: 'amber', REVIEW_PENDING: 'orange', BLOCKED: 'red', REJECTED: 'red', FAILED: 'red', CREATED: 'slate', RISK_ANALYSIS: 'blue' };
export const StatusBadge = ({ status }) => <Badge tone={STATUS_TONE[status] || 'slate'}>{humanize(status)}</Badge>;
const LEVEL_TONE = { LOW: 'green', MEDIUM: 'amber', HIGH: 'orange', CRITICAL: 'red', TRUSTED: 'green', NORMAL: 'blue', ELEVATED_RISK: 'amber', SUSPICIOUS: 'orange', INFO: 'blue', WARNING: 'amber' };
export const RiskBadge = ({ level }) => (level ? <Badge tone={LEVEL_TONE[level] || (level === 'BLOCKED' ? 'red' : 'slate')}>{humanize(level)}</Badge> : <span className="text-slate-500">-</span>);

export const RiskMeter = ({ score }) => {
  const s = Math.max(0, Math.min(100, Number(score) || 0));
  const color = s >= 80 ? 'bg-red-500' : s >= 60 ? 'bg-orange-500' : s >= 35 ? 'bg-amber-400' : 'bg-emerald-500';
  return (
    <div className="flex items-center gap-2" title={`Risk score ${s.toFixed(1)} / 100`}>
      <div className="h-2 w-24 overflow-hidden rounded-full bg-ink-700"><div className={`h-full ${color}`} style={{ width: `${s}%` }} /></div>
      <span className="w-9 text-right text-xs tabular-nums text-slate-300">{s.toFixed(0)}</span>
    </div>
  );
};

export const Field = ({ label, error, children, hint }) => (
  <div><label className="label">{label}</label>{children}{hint && !error && <p className="mt-1 text-xs text-slate-500">{hint}</p>}{error && <p className="mt-1 text-xs text-red-400" role="alert">{error}</p>}</div>
);

export const Modal = ({ open, title, onClose, children, footer }) => {
  useEffect(() => {
    if (!open) return undefined;
    const h = (e) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', h);
    return () => window.removeEventListener('keydown', h);
  }, [open, onClose]);
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4" role="dialog" aria-modal="true" aria-label={title} onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="card w-full max-w-lg">
        <header className="flex items-center justify-between border-b border-ink-700 px-5 py-3"><h3 className="font-semibold text-white">{title}</h3><button onClick={onClose} aria-label="Close" className="text-slate-400 hover:text-white"><X size={18} /></button></header>
        <div className="p-5">{children}</div>
        {footer && <footer className="flex justify-end gap-2 border-t border-ink-700 px-5 py-3">{footer}</footer>}
      </div>
    </div>
  );
};
export const ConfirmDialog = ({ open, title, message, confirmLabel = 'Confirm', danger, busy, onConfirm, onClose, children }) => (
  <Modal open={open} title={title} onClose={onClose} footer={<>
    <button className="btn-secondary" onClick={onClose} disabled={busy}>Cancel</button>
    <button className={danger ? 'btn-danger' : 'btn-primary'} onClick={onConfirm} disabled={busy}>{busy && <Loader2 className="animate-spin" size={16} />}{confirmLabel}</button>
  </>}>
    <p className="text-sm text-slate-300">{message}</p>{children}
  </Modal>
);

export const Pagination = ({ page, totalPages, totalElements, onPage }) => {
  if (!totalPages || totalPages <= 1) return totalElements ? <p className="px-4 py-3 text-xs text-slate-500">{totalElements} result(s)</p> : null;
  return (
    <div className="flex items-center justify-between border-t border-ink-700 px-4 py-3 text-sm text-slate-400">
      <span>Page {page + 1} of {totalPages} - {totalElements} results</span>
      <div className="flex gap-1">
        <button className="btn-secondary px-2 py-1" disabled={page === 0} onClick={() => onPage(page - 1)} aria-label="Previous page"><ChevronLeft size={16} /></button>
        <button className="btn-secondary px-2 py-1" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)} aria-label="Next page"><ChevronRight size={16} /></button>
      </div>
    </div>
  );
};

export const Table = ({ columns, rows, rowKey = 'id', onRow, empty }) => (
  <div className="overflow-x-auto">
    <table className="w-full">
      <thead className="border-b border-ink-700"><tr>{columns.map((c) => <th key={c.key} className="th">{c.title}</th>)}</tr></thead>
      <tbody className="divide-y divide-ink-700/60">
        {rows.map((r, i) => (
          <tr key={r[rowKey] ?? i} className={onRow ? 'cursor-pointer hover:bg-ink-800/60' : ''} onClick={onRow ? () => onRow(r) : undefined}>
            {columns.map((c) => <td key={c.key} className="td">{c.render ? c.render(r) : r[c.key]}</td>)}
          </tr>
        ))}
      </tbody>
    </table>
    {rows.length === 0 && (empty || <EmptyState />)}
  </div>
);

export const Tabs = ({ tabs, value, onChange }) => (
  <div className="mb-4 flex flex-wrap gap-1 rounded-lg border border-ink-700 bg-ink-900 p-1" role="tablist">
    {tabs.map((t) => (
      <button key={t.value} role="tab" aria-selected={value === t.value} onClick={() => onChange(t.value)}
        className={`rounded-md px-3 py-1.5 text-sm ${value === t.value ? 'bg-ink-700 text-white' : 'text-slate-400 hover:text-slate-200'}`}>{t.label}</button>
    ))}
  </div>
);

export const SimBanner = () => (
  <div className="rounded-lg border border-amber-500/30 bg-amber-500/10 px-3 py-2 text-xs text-amber-200">
    Simulated demo wallet - no real money, bank or UPI infrastructure is involved.
  </div>
);
