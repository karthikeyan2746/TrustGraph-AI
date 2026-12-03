import { useState } from 'react';
import { Loader2, Lock, Search, UserPlus } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errFields, errMsg } from '../../services/api.js';
import { useAuth } from '../../context/AuthContext.jsx';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, ConfirmDialog, Field, Loadable, Modal, PageHeader, Pagination, Table } from '../../components/ui.jsx';
import { dt, humanize, inr } from '../../utils/format.js';

export default function Users({ role }) {
  const staff = role === 'FRAUD_ANALYST';
  const { user: me } = useAuth();
  const toast = useToast();
  const [page, setPage] = useState(0);
  const [q, setQ] = useState('');
  const [term, setTerm] = useState('');
  const state = useApi('/api/admin/users', { role, q: term || undefined, page, size: 10 });
  const [target, setTarget] = useState(null);
  const [busy, setBusy] = useState(false);
  const [create, setCreate] = useState(false);
  const [f, setF] = useState({ fullName: '', email: '', password: '', role: 'FRAUD_ANALYST' });
  const [errors, setErrors] = useState({});

  const toggle = async () => {
    setBusy(true);
    try { await api.put(`/api/admin/users/${target.id}/status`, { status: target.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE' }); toast.success('Status updated'); setTarget(null); state.reload(); } catch (e) { toast.error(errMsg(e)); } finally { setBusy(false); }
  };
  const unlock = async (u) => { try { await api.post(`/api/admin/users/${u.id}/unlock`); toast.success('Account unlocked'); state.reload(); } catch (e) { toast.error(errMsg(e)); } };
  const createStaff = async (e) => {
    e.preventDefault(); setBusy(true); setErrors({});
    try { await api.post('/api/admin/users', f); toast.success('Account created'); setCreate(false); setF({ fullName: '', email: '', password: '', role: 'FRAUD_ANALYST' }); state.reload(); }
    catch (err) { setErrors({ ...errFields(err), form: errMsg(err) }); } finally { setBusy(false); }
  };
  return (
    <>
      <PageHeader title={staff ? 'Fraud analyst management' : 'Customer management'} subtitle={staff ? 'Create and manage analyst accounts' : 'View customers and manage account status'}
        actions={staff && <button className="btn-primary" onClick={() => setCreate(true)}><UserPlus size={16} />New staff account</button>} />
      <Card>
        <form className="mb-4 flex gap-3" onSubmit={(e) => { e.preventDefault(); setPage(0); setTerm(q.trim()); }}>
          <div className="relative flex-1"><Search size={16} className="absolute left-3 top-2.5 text-slate-500" /><input className="input pl-9" placeholder="Search name or email" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search users" /></div><button className="btn-secondary">Search</button></form>
        <Loadable state={state}>{(p) => (<>
          <Table rows={p.content} columns={[
            { key: 'fullName', title: 'Name', render: (u) => <div><p className="text-slate-100">{u.fullName}</p><p className="text-xs text-slate-500">{u.email}</p></div> },
            { key: 'role', title: 'Role', render: (u) => humanize(u.role) },
            ...(staff ? [] : [{ key: 'balance', title: 'Wallet', render: (u) => (u.balance != null ? <span>{inr(u.balance)} <span className="font-mono text-xs text-slate-500">{u.account}</span></span> : '-') }]),
            { key: 'status', title: 'Status', render: (u) => <span className="flex gap-1"><Badge tone={u.status === 'ACTIVE' ? 'green' : 'red'}>{u.status}</Badge>{u.locked && <Badge tone="amber">Locked</Badge>}{u.transfersDisabled && <Badge tone="orange">Transfers off</Badge>}</span> },
            { key: 'createdAt', title: 'Created', render: (u) => dt(u.createdAt) },
            { key: 'a', title: '', render: (u) => <span className="flex gap-1">{u.locked && <button className="btn-secondary px-2 py-1 text-xs" onClick={() => unlock(u)}><Lock size={12} />Unlock</button>}
              {u.id !== me.id && <button className="btn-secondary px-2 py-1 text-xs" onClick={() => setTarget(u)}>{u.status === 'ACTIVE' ? 'Disable' : 'Enable'}</button>}</span> }]} />
          <Pagination page={p.page} totalPages={p.totalPages} totalElements={p.totalElements} onPage={setPage} /></>)}</Loadable>
      </Card>
      <ConfirmDialog open={!!target} danger={target?.status === 'ACTIVE'} title={`${target?.status === 'ACTIVE' ? 'Disable' : 'Enable'} account?`} confirmLabel={target?.status === 'ACTIVE' ? 'Disable' : 'Enable'} busy={busy} onConfirm={toggle} onClose={() => setTarget(null)}
        message={`${target?.fullName} (${target?.email}) will ${target?.status === 'ACTIVE' ? 'lose access immediately' : 'regain access'}. This is recorded in the audit log.`} />
      <Modal open={create} title="New staff account" onClose={() => setCreate(false)}>
        <form onSubmit={createStaff} className="space-y-3">
          <Field label="Full name" error={errors.fullName}><input className="input" value={f.fullName} onChange={(e) => setF({ ...f, fullName: e.target.value })} required /></Field>
          <Field label="Email" error={errors.email}><input type="email" className="input" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} required /></Field>
          <Field label="Temporary password" error={errors.password} hint="10+ characters with letters and digits"><input type="password" className="input" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} required minLength={10} autoComplete="new-password" /></Field>
          <Field label="Role"><select className="input" value={f.role} onChange={(e) => setF({ ...f, role: e.target.value })}><option value="FRAUD_ANALYST">Fraud analyst</option><option value="ADMIN">Administrator</option></select></Field>
          {errors.form && <p className="text-sm text-red-400" role="alert">{errors.form}</p>}
          <button className="btn-primary" disabled={busy}>{busy && <Loader2 className="animate-spin" size={16} />}Create account</button></form></Modal>
    </>
  );
}
