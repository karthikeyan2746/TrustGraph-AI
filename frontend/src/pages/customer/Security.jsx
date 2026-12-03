import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Laptop, Lock, MonitorSmartphone, ShieldCheck } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, ConfirmDialog, Loadable, PageHeader, Pagination, StatCard, Table } from '../../components/ui.jsx';
import PasswordForm from '../../components/PasswordForm.jsx';
import { dt, humanize } from '../../utils/format.js';

export default function Security() {
  const toast = useToast();
  const [page, setPage] = useState(0);
  const [lock, setLock] = useState(false);
  const [busy, setBusy] = useState(false);
  const [revoke, setRevoke] = useState(null);
  const overview = useApi('/api/security/overview');
  const events = useApi('/api/security/events', { page, size: 8 });
  const devices = useApi('/api/security/devices');
  const sessions = useApi('/api/auth/sessions');
  const recentTx = useApi('/api/transactions', { page: 0, size: 5 });

  const toggleLock = async (disabled) => {
    setBusy(true);
    try { await api.post('/api/security/transfer-lock', { disabled }); toast.success(disabled ? 'Transfers disabled' : 'Transfers enabled'); setLock(false); overview.reload(); events.reload(); } catch (e) { toast.error(errMsg(e)); } finally { setBusy(false); }
  };
  const doRevoke = async () => {
    setBusy(true);
    try { await api.del(`/api/auth/sessions/${revoke.id}`); toast.success('Session signed out'); setRevoke(null); sessions.reload(); } catch (e) { toast.error(errMsg(e)); } finally { setBusy(false); }
  };

  return (
    <>
      <PageHeader title="Security Centre" subtitle="Your account protection, devices and sessions" />
      <div className="space-y-6">
        <Loadable state={overview}>{(o) => (<>
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Protection status" value={o.protectionStatus} icon={ShieldCheck} tone={o.protectionStatus === 'STRONG' ? 'brand' : 'amber'} />
            <StatCard label="Failed sign-ins (7d)" value={o.recentFailedLogins} icon={Lock} tone={o.recentFailedLogins ? 'red' : 'slate'} />
            <StatCard label="Known devices" value={o.knownDevices} icon={Laptop} tone="azure" />
            <StatCard label="Active sessions" value={o.activeSessions} icon={MonitorSmartphone} tone="azure" />
          </div>
          <div className="grid gap-6 lg:grid-cols-2">
            <Card title="Recommendations"><ul className="space-y-2 text-sm text-slate-300">{o.recommendations.map((r) => <li key={r} className="flex gap-2"><span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-brand-400" />{r}</li>)}</ul>
              {o.unacknowledgedAlerts > 0 && <Link to="/notifications" className="mt-3 inline-block text-sm text-amber-300 underline">{o.unacknowledgedAlerts} alert(s) need your attention</Link>}</Card>
            <Card title="Wallet transfer protection">
              <p className="text-sm text-slate-300">Temporarily disable all outgoing transfers from your simulated wallet if you suspect misuse.</p>
              <p className="mt-3 text-sm">Status: {o.transfersDisabled ? <Badge tone="red">Transfers disabled</Badge> : <Badge tone="green">Transfers enabled</Badge>}</p>
              <button className={`mt-4 ${o.transfersDisabled ? 'btn-primary' : 'btn-danger'}`} onClick={() => (o.transfersDisabled ? toggleLock(false) : setLock(true))}>{o.transfersDisabled ? 'Enable transfers' : 'Disable transfers'}</button></Card>
          </div></>)}</Loadable>
        <div className="grid gap-6 lg:grid-cols-2">
          <Card title="Devices"><Loadable state={devices}>{(rows) => <Table rows={rows} columns={[{ key: 'label', title: 'Device', render: (d) => <span>{d.label} {d.current && <Badge tone="blue">This device</Badge>}</span> },
            { key: 'trusted', title: 'Trust', render: (d) => <Badge tone={d.trusted ? 'green' : 'amber'}>{d.trusted ? 'Known' : 'New'}</Badge> }, { key: 'lastSeen', title: 'Last seen', render: (d) => dt(d.lastSeen) }]} />}</Loadable></Card>
          <Card title="Active sessions"><Loadable state={sessions}>{(rows) => <Table rows={rows} columns={[{ key: 'device', title: 'Browser', render: (s) => <span>{s.device} {s.current && <Badge tone="blue">Current</Badge>}</span> }, { key: 'ipAddress', title: 'IP' },
            { key: 'createdAt', title: 'Started', render: (s) => dt(s.createdAt) }, { key: 'a', title: '', render: (s) => !s.current && <button className="btn-secondary px-2 py-1 text-xs" onClick={() => setRevoke(s)}>Sign out</button> }]} />}</Loadable></Card>
        </div>
        <Card title="Recent security events"><Loadable state={events}>{(p) => (<><Table rows={p.content} columns={[{ key: 'type', title: 'Event', render: (e) => humanize(e.type) },
          { key: 'success', title: 'Result', render: (e) => <Badge tone={e.success ? 'green' : 'red'}>{e.success ? 'Success' : 'Failed'}</Badge> }, { key: 'ipAddress', title: 'IP' }, { key: 'createdAt', title: 'When', render: (e) => dt(e.createdAt) }]} />
          <Pagination page={p.page} totalPages={p.totalPages} totalElements={p.totalElements} onPage={setPage} /></>)}</Loadable></Card>
        <div className="grid gap-6 lg:grid-cols-2">
          <Card title="Change password"><PasswordForm /></Card>
          <Card title="Report a suspicious transaction"><p className="mb-3 text-sm text-slate-400">Pick a recent outgoing transfer to report. You can describe the problem on its receipt page.</p>
            <Loadable state={recentTx}>{(p) => <ul className="space-y-2">{p.content.filter((t) => t.direction === 'OUTGOING').map((t) => <li key={t.id}><Link to={`/transactions/${t.id}`} className="flex items-center justify-between rounded-lg border border-ink-700 px-3 py-2 text-sm hover:bg-ink-800"><span className="font-mono text-xs">{t.reference}</span><span>{t.counterparty}</span><span className="text-brand-400">Report</span></Link></li>)}</ul>}</Loadable></Card>
        </div>
      </div>
      <ConfirmDialog open={lock} danger title="Disable transfers?" confirmLabel="Disable transfers" busy={busy} onConfirm={() => toggleLock(true)} onClose={() => setLock(false)} message="No outgoing transfers will be possible until you re-enable them. Incoming transfers are not affected." />
      <ConfirmDialog open={!!revoke} danger title="Sign out session?" confirmLabel="Sign out" busy={busy} onConfirm={doRevoke} onClose={() => setRevoke(null)} message={`Sign out ${revoke?.device} (${revoke?.ipAddress})?`} />
    </>
  );
}
