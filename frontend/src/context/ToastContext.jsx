import { createContext, useCallback, useContext, useState } from 'react';
import { CheckCircle2, AlertTriangle, Info, X } from 'lucide-react';

const Ctx = createContext(null);
export const useToast = () => useContext(Ctx);

export function ToastProvider({ children }) {
  const [items, setItems] = useState([]);
  const remove = useCallback((id) => setItems((s) => s.filter((t) => t.id !== id)), []);
  const push = useCallback((type, message) => {
    const id = Math.random().toString(36).slice(2);
    setItems((s) => [...s, { id, type, message }]);
    setTimeout(() => remove(id), 5000);
  }, [remove]);
  const api = { success: (m) => push('success', m), error: (m) => push('error', m), info: (m) => push('info', m) };
  const icon = { success: <CheckCircle2 size={18} className="text-brand-400" />, error: <AlertTriangle size={18} className="text-red-400" />, info: <Info size={18} className="text-azure-400" /> };
  return (
    <Ctx.Provider value={api}>
      {children}
      <div className="fixed right-4 top-4 z-[100] flex w-80 flex-col gap-2" role="status" aria-live="polite">
        {items.map((t) => (
          <div key={t.id} className="card flex items-start gap-3 p-3 text-sm">
            {icon[t.type]}
            <span className="flex-1">{t.message}</span>
            <button onClick={() => remove(t.id)} aria-label="Dismiss" className="text-slate-500 hover:text-slate-200"><X size={16} /></button>
          </div>
        ))}
      </div>
    </Ctx.Provider>
  );
}
