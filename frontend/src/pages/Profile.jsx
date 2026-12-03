import { useEffect, useState } from 'react';
import { Loader2 } from 'lucide-react';
import { api, errMsg } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { Card, Field, PageHeader, Badge } from '../components/ui.jsx';
import PasswordForm from '../components/PasswordForm.jsx';
import { dt, humanize } from '../utils/format.js';

export default function Profile() {
  const { user, updateUser } = useAuth();
  const toast = useToast();
  const [cities, setCities] = useState([]);
  const [f, setF] = useState({ fullName: user.fullName, homeCity: user.homeCity || 'Coimbatore' });
  const [busy, setBusy] = useState(false);
  useEffect(() => { api.get('/api/profile/cities').then(setCities).catch(() => {}); }, []);
  const save = async (e) => {
    e.preventDefault(); setBusy(true);
    try { updateUser(await api.put('/api/profile', f)); toast.success('Profile updated'); } catch (er) { toast.error(errMsg(er)); } finally { setBusy(false); }
  };
  return (
    <>
      <PageHeader title="Profile" subtitle="Manage your personal details and password" />
      <div className="grid gap-6 lg:grid-cols-2">
        <Card title="Personal details">
          <form onSubmit={save} className="space-y-3">
            <Field label="Email"><input className="input" value={user.email} disabled /></Field>
            <Field label="Full name"><input className="input" value={f.fullName} onChange={(e) => setF({ ...f, fullName: e.target.value })} required minLength={2} maxLength={120} /></Field>
            {user.role === 'CUSTOMER' && <Field label="Home city" hint="Used as the baseline for location-change detection (simulated)">
              <select className="input" value={f.homeCity} onChange={(e) => setF({ ...f, homeCity: e.target.value })}>{cities.map((c) => <option key={c}>{c}</option>)}</select></Field>}
            {user.accountNumber && <Field label="Your wallet account number" hint="Share this so others can add you as a beneficiary (simulated)"><input className="input font-mono" value={user.accountNumber} readOnly /></Field>}
            <div className="flex items-center gap-3"><button className="btn-primary" disabled={busy}>{busy && <Loader2 className="animate-spin" size={16} />}Save changes</button><Badge tone="blue">{humanize(user.role)}</Badge><span className="text-xs text-slate-500">Member since {dt(user.createdAt)}</span></div>
          </form>
        </Card>
        <Card title="Change password"><PasswordForm /></Card>
      </div>
    </>
  );
}
