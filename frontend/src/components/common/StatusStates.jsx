import { Loader2, AlertCircle, Inbox, Clock, RefreshCw } from 'lucide-react';

export function LoadingState({ label = 'Đang tải dữ liệu...' }) {
  return (
    <div className="flex flex-col items-center justify-center gap-2.5 py-12 text-center text-[#5c6580]">
      <Loader2 className="h-7 w-7 animate-spin text-[#16204f]" />
      <p className="text-sm font-medium">{label}</p>
    </div>
  );
}

export function ErrorState({ message = 'Không tải được dữ liệu.', onRetry }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-rose-200 bg-rose-50/70 p-6 text-center">
      <AlertCircle className="h-7 w-7 text-rose-600" />
      <p className="text-sm font-medium text-rose-800">{message}</p>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="inline-flex items-center gap-1.5 rounded-lg border border-rose-300 bg-white px-3.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50"
        >
          <RefreshCw className="h-3.5 w-3.5" /> Thử lại
        </button>
      )}
    </div>
  );
}

export function EmptyState({ title = 'Chưa có dữ liệu', description = '' }) {
  return (
    <div className="flex flex-col items-center justify-center gap-2 py-12 text-center text-[#5c6580]">
      <Inbox className="h-8 w-8 text-slate-300" />
      <p className="text-sm font-semibold text-[#111936]">{title}</p>
      {description && <p className="max-w-md text-xs text-[#5c6580]">{description}</p>}
    </div>
  );
}

export function PendingApiBanner({ wp, title, description }) {
  return (
    <div className="flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50/80 p-4 text-amber-900">
      <Clock className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
      <div className="text-sm">
        <div className="font-bold">
          {title}
          {wp && <span className="ml-1.5 rounded bg-amber-200/80 px-1.5 py-0.5 text-[11px]">{wp}</span>}
        </div>
        <p className="mt-1 text-xs leading-relaxed text-amber-800">{description}</p>
      </div>
    </div>
  );
}
