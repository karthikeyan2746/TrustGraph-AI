import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { Loader2, ShieldCheck } from 'lucide-react';
import { useAuth } from '../../context/AuthContext.jsx';
import { errFields, errMsg } from '../../services/api.js';
import { Field } from '../../components/ui.jsx';

const CITIES = ['Coimbatore', 'Chennai', 'Bengaluru', 'Kochi', 'Hyderabad', 'Mumbai', 'Delhi', 'Kolkata'];

export default function Register() {
  const { user, register } = useAuth();
  const nav = useNavigate();
  const [f, setF] = useState({ fullName: '', email: '', password: '', confirm: '', homeCity: 'Coimbatore' });
  const [errors, setErrors] = useState({});
  const [busy, setBusy] = useState(false);
  if (user) return <Navigate to="/dashboard" replace />;
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!/^[\p{L} .'-]{2,120}$/u.test(f.fullName)) v.fullName = 'Letters, spaces, . \' - only (2-120 chars)';
    if (!/^\S+@\S+\.\S+$/.test(f.email)) v.email = 'Enter a valid email address';
    if (f.password.length < 10) v.password = 'At least 10 characters';
    else if (!/[A-Za-z]/.test(f.password) || !/\d/.test(f.password)) v.password = 'Use both letters and digits';
    if (f.confirm !== f.password) v.confirm = 'Passwords do not match';
    setErrors(v); if (Object.keys(v).length) return;
    setBusy(true);
    try { await register({ fullName: f.fullName.trim(), email: f.email.trim(), password: f.password, homeCity: f.homeCity }); nav('/dashboard', { replace: true }); }
    catch (err) { const d = errFields(err); setErrors({ ...d, form: errMsg(err) }); }
    finally { setBusy(false); }
  };

  return (
    <div className="flex min-h-full items-center justify-center p-6">
      <div className="w-full max-w-md">
        <div className="mb-6 flex items-center gap-2 text-white"><ShieldCheck className="text-brand-400" size={28} /><span className="text-lg font-semibold">TrustGraph AI</span></div>
        <h1 className="text-2xl font-semibold text-white">Create your simulated wallet</h1>
        <p className="mt-1 text-sm text-slate-400">You will receive demo funds. Nothing here involves real money.</p>
        <form onSubmit={submit} className="mt-6 space-y-4" noValidate>
          <Field label="Full name" error={errors.fullName}><input className="input" value={f.fullName} onChange={set('fullName')} autoComplete="name" required /></Field>
          <Field label="Email" error={errors.email}><input type="email" className="input" value={f.email} onChange={set('email')} autoComplete="email" required /></Field>
          <Field label="Home city" hint="Baseline for simulated location checks"><select className="input" value={f.homeCity} onChange={set('homeCity')}>{CITIES.map((c) => <option key={c}>{c}</option>)}</select></Field>
          <Field label="Password" error={errors.password} hint="10+ characters with letters and digits"><input type="password" className="input" value={f.password} onChange={set('password')} autoComplete="new-password" required /></Field>
          <Field label="Confirm password" error={errors.confirm}><input type="password" className="input" value={f.confirm} onChange={set('confirm')} autoComplete="new-password" required /></Field>
          {errors.form && <p className="rounded-lg border border-red-500/30 bg-red-500/10 px-3 py-2 text-sm text-red-300" role="alert">{errors.form}</p>}
          <button className="btn-primary w-full" disabled={busy}>{busy && <Loader2 className="animate-spin" size={16} />}Create account</button>
        </form>
        <p className="mt-4 text-center text-sm text-slate-400">Already registered? <Link to="/login" className="text-brand-400 hover:underline">Sign in</Link></p>
      </div>
    </div>
  );
}
