import { useEffect, useMemo, useRef, useState } from 'react';
import ForceGraph2D from 'react-force-graph-2d';
import { inr } from '../utils/format.js';

const COLORS = { TRUSTED: '#10b981', NORMAL: '#3b82f6', ELEVATED_RISK: '#f59e0b', SUSPICIOUS: '#f97316', BLOCKED: '#ef4444' };

/** Interactive transaction network. Nodes = accounts (anonymised for staff), links = transfers (width ~ amount). */
export default function NetworkGraph({ graph, onSelect, selectedId, height = 520 }) {
  const wrap = useRef(null);
  const [width, setWidth] = useState(800);
  useEffect(() => {
    const el = wrap.current; if (!el) return undefined;
    const ro = new ResizeObserver(() => setWidth(el.clientWidth));
    ro.observe(el); setWidth(el.clientWidth);
    return () => ro.disconnect();
  }, []);
  const data = useMemo(() => ({
    nodes: graph.nodes.map((n) => ({ ...n })),
    links: graph.edges.map((e) => ({ ...e })),
  }), [graph]);

  return (
    <div ref={wrap} className="overflow-hidden rounded-lg border border-ink-700 bg-ink-950" style={{ height }}>
      <ForceGraph2D
        graphData={data} width={width} height={height} backgroundColor="#070d1a" cooldownTicks={120}
        nodeId="id" nodeRelSize={6}
        nodeLabel={(n) => `${n.label} | ${n.level.replaceAll('_', ' ')}${n.risk ? ` | risk ${n.risk}` : ''}`}
        nodeCanvasObject={(n, ctx, scale) => {
          const r = n.self ? 9 : 5 + Math.min(8, (n.risk || 0) / 12);
          ctx.beginPath(); ctx.arc(n.x, n.y, r, 0, 2 * Math.PI);
          ctx.fillStyle = n.self ? '#2dd4bf' : COLORS[n.level] || '#64748b'; ctx.fill();
          if (n.id === selectedId) { ctx.lineWidth = 2 / scale; ctx.strokeStyle = '#fff'; ctx.stroke(); }
          if (scale > 1.1 || n.self || (n.risk || 0) >= 60) {
            ctx.font = `${10 / Math.max(scale, 0.8)}px Inter, sans-serif`; ctx.fillStyle = '#cbd5e1'; ctx.textAlign = 'center';
            ctx.fillText(n.label, n.x, n.y + r + 9 / Math.max(scale, 0.8));
          }
        }}
        nodePointerAreaPaint={(n, color, ctx) => { ctx.fillStyle = color; ctx.beginPath(); ctx.arc(n.x, n.y, 12, 0, 2 * Math.PI); ctx.fill(); }}
        linkColor={(l) => (l.suspicious ? '#ef4444' : '#334a73')}
        linkWidth={(l) => Math.min(5, 0.8 + Math.log10(Number(l.amount) + 1) / 2)}
        linkDirectionalArrowLength={5} linkDirectionalArrowRelPos={0.9}
        linkLabel={(l) => `${inr(l.amount)} in ${l.count} transfer(s)${l.suspicious ? ' - suspicious' : ''}`}
        onNodeClick={(n) => onSelect && onSelect(n)}
      />
      <div className="pointer-events-none relative -mt-8 flex gap-3 px-3 text-[11px] text-slate-400">
        {Object.entries(COLORS).map(([k, c]) => <span key={k} className="flex items-center gap-1"><i className="inline-block h-2.5 w-2.5 rounded-full" style={{ background: c }} />{k.replaceAll('_', ' ').toLowerCase()}</span>)}
        <span className="flex items-center gap-1"><i className="inline-block h-0.5 w-4 bg-red-500" />suspicious link</span>
      </div>
    </div>
  );
}
