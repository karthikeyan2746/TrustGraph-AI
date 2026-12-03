export const inr = (v) =>
  v === null || v === undefined || v === '' ? '-' : new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(Number(v));
export const dt = (v) => (v ? new Date(v).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }) : '-');
export const day = (v) => (v ? new Date(v).toLocaleDateString('en-IN', { day: '2-digit', month: 'short' }) : '-');
export const num = (v, d = 1) => (v === null || v === undefined ? '-' : Number(v).toFixed(d));
export const pct = (v, d = 1) => (v === null || v === undefined ? '-' : (Number(v) * 100).toFixed(d) + '%');
export const humanize = (s) => (s ? s.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase()) : '');
export const newIdempotencyKey = () => 'tx-' + (crypto.randomUUID ? crypto.randomUUID() : Date.now() + '-' + Math.random().toString(16).slice(2));
export const ROLE_HOME = { CUSTOMER: '/dashboard', FRAUD_ANALYST: '/analyst', ADMIN: '/admin' };
