import { useState } from 'react';
import { Bell, Check } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, EmptyState, Loadable, PageHeader, Pagination } from '../../components/ui.jsx';
import { dt } from '../../utils/format.js';
import { Link } from 'react-router-dom';

const TONE = { INFO: 'blue', WARNING: 'amber', CRITICAL: 'red' };
export default function Notifications() {
  const [page, setPage] = useState(0);
  const toast = useToast();
  const state = useApi('/api/security/notifications', { page, size: 10 });
  const ack = async (n) => { try { await api.post(`/api/security/notifications/${n.id}/ack`); state.reload(); } catch (e) { toast.error(errMsg(e)); } };
  return (
    <>
      <PageHeader title="Notifications" subtitle="Security alerts and transfer updates" />
      <Card>
        <Loadable state={state}>{(p) => p.content.length === 0 ? <EmptyState title="No notifications" icon={Bell} /> : (<>
          <ul className="divide-y divide-ink-700/60">{p.content.map((n) => (
            <li key={n.id} className={`flex items-start gap-4 py-4 ${n.acknowledged ? 'opacity-60' : ''}`}>
              <Badge tone={TONE[n.severity]}>{n.severity}</Badge>
              <div className="min-w-0 flex-1"><p className="font-medium text-white">{n.title}</p><p className="text-sm text-slate-300">{n.message}</p><p className="mt-1 text-xs text-slate-500">{dt(n.createdAt)}{n.transactionId && <> - <Link className="text-brand-400 hover:underline" to={`/transactions/${n.transactionId}`}>view transaction</Link></>}</p></div>
              {!n.acknowledged ? <button className="btn-secondary px-3 py-1.5 text-xs" onClick={() => ack(n)}><Check size={14} />Acknowledge</button> : <span className="text-xs text-slate-500">Acknowledged</span>}
            </li>))}</ul>
          <Pagination page={p.page} totalPages={p.totalPages} totalElements={p.totalElements} onPage={setPage} /></>)}</Loadable>
      </Card>
    </>
  );
}
