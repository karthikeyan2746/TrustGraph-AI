import { useState } from 'react';
import { Loader2 } from 'lucide-react';
import useApi from '../../hooks/useApi.js';
import { api, errMsg } from '../../services/api.js';
import { useToast } from '../../context/ToastContext.jsx';
import { Badge, Card, Field, Loadable, Modal, PageHeader, Table } from '../../components/ui.jsx';
import { dt, humanize } from '../../utils/format.js';

export default function Rules() {
  const state = useApi('/api/admin/fraud-configuration');
  const toast = useToast();
  const [edit, setEdit] = useState(null);
  const [busy, setBusy] = useState(false);
  const save = async (e) => {
    e.preventDefault(); setBusy(true);
    try { await api.put(`/api/admin/fraud-rules/${edit.id}`, { enabled: edit.enabled, thresholdValue: Number(edit.thresholdValue), minAction: edit.minAction }); toast.success('Rule updated and audited'); setEdit(null); state.reload(); }
    catch (err) { toast.error(errMsg(err)); } finally { setBusy(false); }
  };
  return (
    <>
      <PageHeader title="Fraud rules" subtitle="Policy rules set a minimum decision on top of the AI score (most restrictive wins)" />
      <Card><Loadable state={state}>{(c) => (
        <Table rows={c.rules} onRow={(r) => setEdit({ ...r })} columns={[
          { key: 'name', title: 'Rule', render: (r) => <div><p className="text-slate-100">{r.name}</p><p className="text-xs text-slate-500">{r.description}</p></div> },
          { key: 'thresholdValue', title: 'Threshold' }, { key: 'minAction', title: 'Minimum action', render: (r) => humanize(r.minAction) },
          { key: 'enabled', title: 'State', render: (r) => <Badge tone={r.enabled ? 'green' : 'slate'}>{r.enabled ? 'Enabled' : 'Disabled'}</Badge> }, { key: 'updatedAt', title: 'Updated', render: (r) => dt(r.updatedAt) },
          { key: 'a', title: '', render: () => <span className="text-xs text-brand-400">Edit</span> }]} />)}</Loadable></Card>
      <Modal open={!!edit} title={edit?.name || ''} onClose={() => setEdit(null)}>{edit && (
        <form onSubmit={save} className="space-y-3">
          <p className="text-sm text-slate-400">{edit.description}</p>
          <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={edit.enabled} onChange={(e) => setEdit({ ...edit, enabled: e.target.checked })} />Rule enabled</label>
          <Field label="Threshold value"><input type="number" step="0.01" min="0" className="input" value={edit.thresholdValue} onChange={(e) => setEdit({ ...edit, thresholdValue: e.target.value })} required /></Field>
          <Field label="Minimum action"><select className="input" value={edit.minAction} onChange={(e) => setEdit({ ...edit, minAction: e.target.value })}><option value="STEP_UP_REQUIRED">Step-up required</option><option value="REVIEW_PENDING">Review pending</option><option value="BLOCKED">Blocked</option></select></Field>
          <button className="btn-primary" disabled={busy}>{busy && <Loader2 className="animate-spin" size={16} />}Save rule</button></form>)}</Modal>
    </>
  );
}
