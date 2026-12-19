import { useEffect, useRef, useState } from 'react';
import { Volume2, Play, Pause, Lock, RotateCcw, AlertCircle } from 'lucide-react';
import { formatTimerClock } from '../../utils/format';

export default function AudioExamPlayer({
  src,
  title = 'File nghe TOEIC',
  lockReplay = false,
  playLimit = 1,
  playCount = 0,
  onPlayStarted,
  onPlayCompleted,
  allowFreeControls = false,
}) {
  const audioRef = useRef(null);
  const completedRef = useRef(false);
  const [isPlaying, setIsPlaying] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [loadError, setLoadError] = useState('');

  const effectiveLimit = Math.max(1, Number(playLimit) || 1);
  const exhausted = lockReplay && !allowFreeControls && playCount >= effectiveLimit;

  useEffect(() => {
    setIsPlaying(false);
    setCurrentTime(0);
    setDuration(0);
    setLoadError('');
    completedRef.current = false;
  }, [src]);

  useEffect(() => {
    const el = audioRef.current;
    if (!el) return;

    const handleLoaded = () => setDuration(el.duration || 0);
    const handleTime = () => setCurrentTime(el.currentTime || 0);
    const handlePlay = () => {
      setIsPlaying(true);
      completedRef.current = false;
      onPlayStarted?.();
    };
    const handlePause = () => setIsPlaying(false);
    const handleEnded = () => {
      setIsPlaying(false);
      if (!completedRef.current) {
        completedRef.current = true;
        onPlayCompleted?.();
      }
    };
    const handleError = () => {
      setIsPlaying(false);
      setLoadError('Không thể tải tệp âm thanh. Kiểm tra kết nối hoặc tải lại trang.');
    };

    el.addEventListener('loadedmetadata', handleLoaded);
    el.addEventListener('timeupdate', handleTime);
    el.addEventListener('play', handlePlay);
    el.addEventListener('pause', handlePause);
    el.addEventListener('ended', handleEnded);
    el.addEventListener('error', handleError);

    return () => {
      el.removeEventListener('loadedmetadata', handleLoaded);
      el.removeEventListener('timeupdate', handleTime);
      el.removeEventListener('play', handlePlay);
      el.removeEventListener('pause', handlePause);
      el.removeEventListener('ended', handleEnded);
      el.removeEventListener('error', handleError);
    };
  }, [onPlayStarted, onPlayCompleted]);

  const togglePlay = async () => {
    const el = audioRef.current;
    if (!el || exhausted) return;
    setLoadError('');
    try {
      if (el.paused) {
        await el.play();
      } else if (!lockReplay || allowFreeControls) {
        el.pause();
      }
    } catch {
      setLoadError('Trình duyệt chặn phát âm thanh. Hãy bấm lại nút Phát audio.');
    }
  };

  if (!src) {
    return null;
  }

  if (allowFreeControls || !lockReplay) {
    return (
      <div className="rounded-lg border border-teal-200 bg-teal-50/70 p-3.5">
        <div className="mb-2 flex items-center justify-between gap-2 text-xs font-semibold text-[#0e9384]">
          <span className="inline-flex items-center gap-1.5">
            <Volume2 className="h-4 w-4" />
            {title}
          </span>
          <span className="inline-flex items-center gap-1 rounded bg-white px-2 py-0.5 text-[11px] font-medium text-teal-700 border border-teal-200">
            <RotateCcw className="h-3 w-3" /> Có thể tua lại
          </span>
        </div>
        <audio controls preload="metadata" src={src} className="w-full" />
      </div>
    );
  }

  const pct = duration > 0 ? Math.min(100, Math.round((currentTime / duration) * 100)) : 0;

  return (
    <div className="rounded-lg border border-teal-200 bg-teal-50/80 p-3.5">
      <audio ref={audioRef} preload="metadata" src={src} />
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Volume2 className="h-4 w-4 text-[#0e9384]" />
          <span className="text-xs font-bold text-[#111936]">{title}</span>
        </div>
        <span
          className={`inline-flex items-center gap-1 rounded px-2 py-0.5 text-[11px] font-bold ${
            exhausted
              ? 'bg-slate-200 text-slate-700'
              : 'bg-teal-100 text-[#0e9384]'
          }`}
        >
          {exhausted && <Lock className="h-3 w-3" />}
          Đã phát {Math.min(playCount, effectiveLimit)}/{effectiveLimit} lần
        </span>
      </div>

      <div className="mt-3 flex items-center gap-3">
        <button
          type="button"
          onClick={togglePlay}
          disabled={exhausted || isPlaying}
          className={`inline-flex shrink-0 items-center gap-1.5 rounded-lg px-3.5 py-2 text-xs font-bold transition ${
            exhausted
              ? 'cursor-not-allowed bg-slate-200 text-slate-500'
              : isPlaying
                ? 'bg-[#0e9384] text-white opacity-90'
                : 'bg-[#16204f] text-white hover:bg-[#0f1738]'
          }`}
        >
          {exhausted ? (
            <>
              <Lock className="h-3.5 w-3.5" /> Đã khóa nghe lại
            </>
          ) : isPlaying ? (
            <>
              <Pause className="h-3.5 w-3.5 animate-pulse" /> Đang phát...
            </>
          ) : (
            <>
              <Play className="h-3.5 w-3.5" /> Phát audio
            </>
          )}
        </button>

        <div className="min-w-0 flex-1">
          <div className="h-2.5 w-full overflow-hidden rounded-full bg-teal-100">
            <div
              className="h-full rounded-full bg-[#0e9384] transition-all duration-200"
              style={{ width: `${pct}%` }}
            />
          </div>
          <div className="mt-1 flex justify-between text-[11px] font-medium text-[#5c6580] tabular-nums">
            <span>{formatTimerClock(Math.floor(currentTime))}</span>
            <span>
              Chế độ Full Test · Không tua lại ({formatTimerClock(Math.floor(duration))})
            </span>
          </div>
        </div>
      </div>

      {loadError && (
        <div className="mt-2 flex items-center gap-1.5 text-xs text-rose-600">
          <AlertCircle className="h-3.5 w-3.5 shrink-0" />
          <span>{loadError}</span>
        </div>
      )}
    </div>
  );
}
