import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { Loader2, ShieldCheck, Network, Fingerprint, Radar } from 'lucide-react';
import { useAuth } from '../../context/AuthContext.jsx';
import { errMsg, setDeviceId } from '../../services/api.js';
import { Field } from '../../components/ui.jsx';
import { ROLE_HOME } from '../../utils/format.js';

const DEMO = [['Customer (Alice)', 'alice'], ['Customer (Bob)', 'bob'], ['Fraud Analyst', 'analyst'], ['Administrator', 'admin']];

export default function Login() {
  const { user, login } = useAuth();
  const nav = useNavigate();
  const loc = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  if (user) return <Navigate to={ROLE_HOME[user.role]} replace />;

  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setError('');
    try { const u = await login(email, password); nav(loc.state?.from || ROLE_HOME[u.role], { replace: true }); }
    catch (err) { setError(errMsg(err, 'Sign-in failed')); }
    finally { setBusy(false); }
  };
  const fillDemo = (local) => { setDeviceId('demo-device-' + local); setEmail(`${local}@trustgraph.demo`); };

  return (
    <div className="grid min-h-full lg:grid-cols-2">
      <div className="hidden flex-col justify-between bg-gradient-to-br from-ink-900 via-ink-950 to-ink-900 p-12 lg:flex">
        <div className="flex items-center gap-2 text-white"><ShieldCheck className="text-brand-400" size={30} /><span className="text-xl font-semibold">TrustGraph AI</span></div>
        <div>
          <h1 className="text-4xl font-semibold leading-tight text-white">Protect every transaction.<br /><span className="text-brand-400">Detect every threat.</span><br />Build financial trust.</h1>
          <p className="mt-4 max-w-md text-slate-400">An AI-powered fraud prevention ecosystem: behavioural analysis, beneficiary intelligence and graph-based mule-network detection before money moves.</p>
          <ul className="mt-8 space-y-3 text-sm text-slate-300">
            <li className="flex gap-3"><Radar className="text-azure-400" size={18} />Hybrid ML + rules + graph risk scoring (0-100)</li>
            <li className="flex gap-3"><Fingerprint className="text-azure-400" size={18} />Adaptive authentication for medium and high risk</li>
            <li className="flex gap-3"><Network className="text-azure-400" size={18} />Explainable decisions for customers and analysts</li>
          </ul>
        </div>
        <p className="text-xs text-slate-500">Simulated wallet environment. No real money or banking connectivity.</p>
      </div>
      <div className="flex items-center justify-center p-6">
        <div className="w-full max-w-sm">
          <h2 className="text-2xl font-semibold text-white">Sign in</h2>
          <p className="mt-1 text-sm text-slate-400">Customers, fraud analysts and administrators</p>
          <form onSubmit={submit} className="mt-6 space-y-4">
            <Field label="Email"><input type="email" autoComplete="username" className="input" value={email} onChange={(e) => setEmail(e.target.value)} required autoFocus /></Field>
            <Field label="Password"><input type="password" autoComplete="current-password" className="input" value={password} onChange={(e) => setPassword(e.target.value)} required /></Field>
            {error && <p className="rounded-lg border border-red-500/30 bg-red-500/10 px-3 py-2 text-sm text-red-300" role="alert">{error}</p>}
            <button className="btn-primary w-full" disabled={busy}>{busy && <Loader2 className="animate-spin" size={16} />}Sign in</button>
          </form>
          <p className="mt-4 text-center text-sm text-slate-400">New customer? <Link to="/register" className="text-brand-400 hover:underline">Create a simulated wallet</Link></p>
          {import.meta.env.DEV && (
            <div className="mt-8 rounded-lg border border-ink-700 p-3">
              <p className="mb-2 text-xs uppercase tracking-wide text-slate-500">Development demo accounts</p>
              <div className="grid grid-cols-2 gap-2">{DEMO.map(([l, k]) => <button key={k} type="button" className="btn-secondary px-2 py-1.5 text-xs" onClick={() => fillDemo(k)}>{l}</button>)}</div>
              <p className="mt-2 text-[11px] text-slate-500">Fills a local demo email only. Enter the password configured in SEED_DEMO_PASSWORD.</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
