import { createContext, useCallback, useContext, useState } from 'react';
import { CheckCircle2, AlertTriangle, Info, ShieldCheck, X } from 'lucide-react';

const ToastContext = createContext(null);

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const removeToast = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const showToast = useCallback(
    (title, text = '', type = 'success') => {
      const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      setToasts((prev) => [...prev, { id, title, text, type }]);
      setTimeout(() => removeToast(id), 4000);
    },
    [removeToast]
  );

  const iconMap = {
    success: { Icon: CheckCircle2, wrap: 'bg-emerald-50 text-emerald-600' },
    error: { Icon: AlertTriangle, wrap: 'bg-rose-50 text-rose-600' },
    info: { Icon: Info, wrap: 'bg-sky-50 text-sky-600' },
    admin: { Icon: ShieldCheck, wrap: 'bg-blue-50 text-blue-600' },
  };

  return (
    <ToastContext.Provider value={{ showToast }}>
      {children}
      <div aria-live="polite" className="fixed right-4 top-4 z-[90] flex w-full max-w-sm flex-col gap-2 pointer-events-none px-2 sm:px-0">
        {toasts.map((t) => {
          const cfg = iconMap[t.type] || iconMap.success;
          const IconComp = cfg.Icon;
          return (
            <div
              key={t.id}
              role="alert"
              className="pointer-events-auto flex items-start gap-3 rounded-lg border border-slate-200 bg-white p-3.5 shadow-sm transition-all"
            >
              <div className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-lg ${cfg.wrap}`}>
                <IconComp className="h-4 w-4" />
              </div>
              <div className="min-w-0 flex-1">
                <p className="text-sm font-bold text-[#111936]">{t.title}</p>
                {t.text && <p className="mt-0.5 text-xs text-[#5c6580]">{t.text}</p>}
              </div>
              <button
                type="button"
                onClick={() => removeToast(t.id)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
                aria-label="Đóng thông báo"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error('useToast must be used within ToastProvider');
  return ctx;
}
