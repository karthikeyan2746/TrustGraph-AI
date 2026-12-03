import { Area, AreaChart, Bar, BarChart, CartesianGrid, Cell, Legend, Line, LineChart, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { day, inr } from '../utils/format.js';

const AXIS = { stroke: '#64748b', fontSize: 11, tickLine: false, axisLine: false };
const TIP = { contentStyle: { background: '#0f192e', border: '1px solid #1c2b48', borderRadius: 8, fontSize: 12 }, labelStyle: { color: '#cbd5e1' } };
export const RISK_COLORS = { LOW: '#10b981', MEDIUM: '#f59e0b', HIGH: '#f97316', CRITICAL: '#ef4444' };
const Box = ({ children, h = 260 }) => <div style={{ height: h }}><ResponsiveContainer width="100%" height="100%">{children}</ResponsiveContainer></div>;

export const VolumeChart = ({ data }) => (
  <Box><AreaChart data={data} margin={{ left: -10, right: 8, top: 8 }}>
    <defs><linearGradient id="vol" x1="0" y1="0" x2="0" y2="1"><stop offset="5%" stopColor="#14b8a6" stopOpacity={0.5} /><stop offset="95%" stopColor="#14b8a6" stopOpacity={0} /></linearGradient></defs>
    <CartesianGrid stroke="#1c2b48" strokeDasharray="3 3" vertical={false} /><XAxis dataKey="date" tickFormatter={day} {...AXIS} /><YAxis {...AXIS} tickFormatter={(v) => (v >= 1000 ? v / 1000 + 'k' : v)} />
    <Tooltip {...TIP} labelFormatter={day} formatter={(v) => inr(v)} /><Area type="monotone" dataKey="volume" name="Volume" stroke="#14b8a6" fill="url(#vol)" strokeWidth={2} />
  </AreaChart></Box>
);
export const NormalVsSuspicious = ({ data }) => (
  <Box><BarChart data={data} margin={{ left: -20, right: 8, top: 8 }}>
    <CartesianGrid stroke="#1c2b48" strokeDasharray="3 3" vertical={false} /><XAxis dataKey="date" tickFormatter={day} {...AXIS} /><YAxis allowDecimals={false} {...AXIS} />
    <Tooltip {...TIP} labelFormatter={day} /><Legend wrapperStyle={{ fontSize: 12 }} />
    <Bar dataKey="normal" name="Normal" stackId="a" fill="#3b82f6" /><Bar dataKey="suspicious" name="Suspicious" stackId="a" fill="#f97316" radius={[3, 3, 0, 0]} />
  </BarChart></Box>
);
export const DailyActivity = ({ data }) => (
  <Box><BarChart data={data} margin={{ left: -20, right: 8, top: 8 }}>
    <CartesianGrid stroke="#1c2b48" strokeDasharray="3 3" vertical={false} /><XAxis dataKey="date" tickFormatter={day} {...AXIS} /><YAxis allowDecimals={false} {...AXIS} />
    <Tooltip {...TIP} labelFormatter={day} /><Bar dataKey="total" name="Transactions" fill="#2dd4bf" radius={[3, 3, 0, 0]} /><Bar dataKey="blocked" name="Blocked" fill="#ef4444" radius={[3, 3, 0, 0]} />
  </BarChart></Box>
);
export const FraudTrend = ({ data }) => (
  <Box><LineChart data={data} margin={{ left: -10, right: 8, top: 8 }}>
    <CartesianGrid stroke="#1c2b48" strokeDasharray="3 3" vertical={false} /><XAxis dataKey="date" tickFormatter={day} {...AXIS} /><YAxis unit="%" {...AXIS} />
    <Tooltip {...TIP} labelFormatter={day} formatter={(v) => v + '%'} /><Line type="monotone" dataKey="suspiciousRate" name="Suspicious rate" stroke="#f97316" strokeWidth={2} dot={false} />
  </LineChart></Box>
);
export const RiskDistribution = ({ data }) => {
  const total = data.reduce((a, b) => a + b.count, 0);
  if (!total) return <p className="py-16 text-center text-sm text-slate-500">No analysed transactions in this period.</p>;
  return (
    <Box><PieChart><Tooltip {...TIP} /><Legend wrapperStyle={{ fontSize: 12 }} />
      <Pie data={data} dataKey="count" nameKey="level" innerRadius={55} outerRadius={90} paddingAngle={2} stroke="none">{data.map((d) => <Cell key={d.level} fill={RISK_COLORS[d.level]} />)}</Pie>
    </PieChart></Box>
  );
};
export const AmountDistribution = ({ data }) => (
  <Box><BarChart data={data} margin={{ left: -20, right: 8, top: 8 }}>
    <CartesianGrid stroke="#1c2b48" strokeDasharray="3 3" vertical={false} /><XAxis dataKey="bucket" {...AXIS} /><YAxis allowDecimals={false} {...AXIS} />
    <Tooltip {...TIP} /><Bar dataKey="count" name="Transactions" fill="#60a5fa" radius={[3, 3, 0, 0]} />
  </BarChart></Box>
);
export const SpendChart = ({ data }) => (
  <Box h={220}><BarChart data={data} margin={{ left: -10, right: 8, top: 8 }}>
    <CartesianGrid stroke="#1c2b48" strokeDasharray="3 3" vertical={false} /><XAxis dataKey="date" tickFormatter={day} {...AXIS} /><YAxis {...AXIS} />
    <Tooltip {...TIP} labelFormatter={day} formatter={(v) => inr(v)} /><Legend wrapperStyle={{ fontSize: 12 }} />
    <Bar dataKey="sent" name="Sent" fill="#3b82f6" radius={[3, 3, 0, 0]} /><Bar dataKey="received" name="Received" fill="#14b8a6" radius={[3, 3, 0, 0]} />
  </BarChart></Box>
);
