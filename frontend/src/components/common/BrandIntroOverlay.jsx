import { useCallback, useEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import BrandMark from './BrandMark';
import './brand-intro.css';

export const INTRO_SEEN_KEY = 'gotoeic_brand_intro_seen';
const INTRO_MARK_SEEN_MS = 600;
const INTRO_FADE_MS = 2500;
const INTRO_END_MS = 3000;
const DISMISS_FADE_MS = 320;

export default function BrandIntroOverlay() {
  const [visible, setVisible] = useState(() => {
    if (typeof window === 'undefined') return false;
    try {
      return window.sessionStorage.getItem(INTRO_SEEN_KEY) !== '1';
    } catch {
      return true;
    }
  });
  const [fading, setFading] = useState(false);

  const timersRef = useRef([]);
  const mountedRef = useRef(true);

  const clearAllTimers = useCallback(() => {
    timersRef.current.forEach((id) => window.clearTimeout(id));
    timersRef.current = [];
  }, []);

  const markSeen = useCallback(() => {
    try {
      window.sessionStorage.setItem(INTRO_SEEN_KEY, '1');
    } catch {
      // Ignore storage errors in restricted browser contexts
    }
  }, []);

  const dismiss = useCallback(() => {
    clearAllTimers();
    markSeen();
    setFading(true);
    const hideId = window.setTimeout(() => {
      if (mountedRef.current) {
        setVisible(false);
      }
    }, DISMISS_FADE_MS);
    timersRef.current.push(hideId);
  }, [clearAllTimers, markSeen]);

  useEffect(() => {
    mountedRef.current = true;
    if (!visible) return undefined;

    const scrollY = window.scrollY || window.pageYOffset || 0;
    const rootEl = document.documentElement;
    const bodyEl = document.body;
    const prevHtmlOverflow = rootEl.style.overflow;
    const prevBodyOverflow = bodyEl.style.overflow;
    const prevBodyPosition = bodyEl.style.position;
    const prevBodyTop = bodyEl.style.top;
    const prevBodyLeft = bodyEl.style.left;
    const prevBodyRight = bodyEl.style.right;
    const prevBodyWidth = bodyEl.style.width;
    const prevHtmlOverscroll = rootEl.style.overscrollBehavior;
    const prevBodyOverscroll = bodyEl.style.overscrollBehavior;

    rootEl.style.overflow = 'hidden';
    bodyEl.style.overflow = 'hidden';
    bodyEl.style.position = 'fixed';
    bodyEl.style.top = `-${scrollY}px`;
    bodyEl.style.left = '0';
    bodyEl.style.right = '0';
    bodyEl.style.width = '100%';
    rootEl.style.overscrollBehavior = 'none';
    bodyEl.style.overscrollBehavior = 'none';

    const markId = window.setTimeout(markSeen, INTRO_MARK_SEEN_MS);
    const fadeId = window.setTimeout(() => {
      markSeen();
      if (mountedRef.current) setFading(true);
    }, INTRO_FADE_MS);
    const endId = window.setTimeout(() => {
      markSeen();
      if (mountedRef.current) setVisible(false);
    }, INTRO_END_MS);

    timersRef.current = [markId, fadeId, endId];

    const preventWheel = (e) => {
      e.preventDefault();
    };
    const preventTouchMove = (e) => {
      e.preventDefault();
    };
    const scrollKeys = new Set([
      ' ',
      'Spacebar',
      'PageUp',
      'PageDown',
      'End',
      'Home',
      'ArrowUp',
      'ArrowDown',
    ]);
    const onKeyDown = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        dismiss();
        return;
      }
      if (scrollKeys.has(e.key)) {
        e.preventDefault();
      }
    };
    window.addEventListener('wheel', preventWheel, { passive: false });
    window.addEventListener('touchmove', preventTouchMove, { passive: false });
    window.addEventListener('keydown', onKeyDown);

    return () => {
      mountedRef.current = false;
      clearAllTimers();
      window.removeEventListener('wheel', preventWheel);
      window.removeEventListener('touchmove', preventTouchMove);
      window.removeEventListener('keydown', onKeyDown);
      rootEl.style.overflow = prevHtmlOverflow;
      bodyEl.style.overflow = prevBodyOverflow;
      bodyEl.style.position = prevBodyPosition;
      bodyEl.style.top = prevBodyTop;
      bodyEl.style.left = prevBodyLeft;
      bodyEl.style.right = prevBodyRight;
      bodyEl.style.width = prevBodyWidth;
      rootEl.style.overscrollBehavior = prevHtmlOverscroll;
      bodyEl.style.overscrollBehavior = prevBodyOverscroll;
      if (scrollY > 0) {
        window.scrollTo({ top: scrollY, behavior: 'auto' });
      }
    };
  }, [visible, dismiss, markSeen, clearAllTimers]);

  if (!visible) return null;

  return (
    <div
      role="dialog"
      aria-modal="false"
      aria-label="Giới thiệu thương hiệu GoToeic"
      data-testid="brand-intro-overlay"
      data-state={fading ? 'fading' : 'visible'}
      className={`gt-intro-overlay flex flex-col items-center justify-center bg-[#16204f] px-6 text-white ${
        fading ? 'gt-intro-overlay--fading' : ''
      }`}
    >
      <div className="absolute inset-x-0 top-0 h-1 bg-white/15">
        <div className="gt-intro-progress h-full bg-[#ffc933]" />
      </div>

      <button
        type="button"
        data-testid="brand-intro-skip"
        onClick={dismiss}
        className="absolute right-5 top-5 inline-flex items-center gap-1.5 rounded-lg border border-white/25 bg-white/10 px-3.5 py-1.5 text-xs font-semibold text-white transition hover:border-white/60 hover:bg-white/20"
      >
        Bỏ qua <X className="h-3.5 w-3.5" />
      </button>

      <div className="max-w-md text-center">
        <div className="gt-intro-badge inline-flex flex-col items-center">
          <BrandMark size="lg" tone="light" />
        </div>
        <div className="gt-intro-divider mx-auto mt-4 h-0.5 w-16 rounded-full bg-[#ffc933]" />
        <div className="gt-intro-subtitle mt-4 space-y-2">
          <p className="text-sm font-semibold tracking-wide text-[#ffc933] sm:text-base">
            Luyện thi TOEIC chuẩn 4 kỹ năng
          </p>
          <p className="text-xs text-slate-300 sm:text-sm">
            Listening · Reading · Speaking · Writing
          </p>
        </div>
      </div>
    </div>
  );
}
