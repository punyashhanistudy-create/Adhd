import React, { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { Download, WifiOff } from 'lucide-react';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

export function usePWAInstall() {
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [isInstalled, setIsInstalled] = useState(false);
  const [isIOS, setIsIOS] = useState(false);

  useEffect(() => {
    const isStandalone =
      window.matchMedia('(display-mode: standalone)').matches ||
      (window.navigator as unknown as { standalone?: boolean }).standalone === true;
    setIsInstalled(isStandalone);

    const ua = window.navigator.userAgent.toLowerCase();
    setIsIOS(/iphone|ipad|ipod/.test(ua));

    const handlePrompt = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };
    const handleInstalled = () => {
      setIsInstalled(true);
      setDeferredPrompt(null);
    };

    window.addEventListener('beforeinstallprompt', handlePrompt);
    window.addEventListener('appinstalled', handleInstalled);
    return () => {
      window.removeEventListener('beforeinstallprompt', handlePrompt);
      window.removeEventListener('appinstalled', handleInstalled);
    };
  }, []);

  const install = async () => {
    if (!deferredPrompt) return false;
    await deferredPrompt.prompt();
    const { outcome } = await deferredPrompt.userChoice;
    if (outcome === 'accepted') {
      setIsInstalled(true);
      setDeferredPrompt(null);
      return true;
    }
    return false;
  };

  return { isInstallable: !!deferredPrompt, isInstalled, isIOS, install };
}

export function useOnlineStatus() {
  const [isOnline, setIsOnline] = useState(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  useEffect(() => {
    const on = () => setIsOnline(true);
    const off = () => setIsOnline(false);
    window.addEventListener('online', on);
    window.addEventListener('offline', off);
    return () => {
      window.removeEventListener('online', on);
      window.removeEventListener('offline', off);
    };
  }, []);

  return isOnline;
}

export const PWAInstallButton: React.FC<{ variant?: 'compact' | 'full' }> = ({
  variant = 'full',
}) => {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);

  if (isInstalled) {
    return variant === 'full' ? (
      <p className="text-xs text-emerald-300">Installed on this device for offline training.</p>
    ) : null;
  }

  const handleClick = async () => {
    if (isInstallable) {
      const accepted = await install();
      if (!accepted) return;
      return;
    }
    setShowGuide(true);
  };

  const modalNode = showGuide ? (
    <div
      className="fixed inset-0 z-[100] flex items-center justify-center bg-black/80 p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Install FocusDrive app"
    >
      <div className="w-full max-w-md rounded-2xl bg-[#0d1726] border border-slate-700 p-6 space-y-4 text-left shadow-2xl">
        <div>
          <h3 className="font-display text-xl font-bold text-white">
            Install FocusDrive Offline App
          </h3>
          <p className="text-xs text-slate-400 mt-1 leading-relaxed">
            FocusDrive is a Progressive Web App (PWA) that runs offline with local session storage once installed.
          </p>
        </div>

        <div className="space-y-3 text-xs text-slate-200 leading-relaxed">
          <div className={`rounded-xl border p-3.5 ${!isIOS ? 'border-cyan-500/50 bg-cyan-950/20' : 'border-slate-800 bg-[#08101c]'}`}>
            <div className="font-semibold text-white mb-1">Android Chrome</div>
            <p className="text-slate-300">
              Tap the browser menu (<strong>&#8942;</strong>) and choose <strong>Install app</strong> or <strong>Add to Home screen</strong>.
            </p>
          </div>

          <div className="rounded-xl border border-slate-800 bg-[#08101c] p-3.5">
            <div className="font-semibold text-white mb-1">Desktop Chrome / Edge</div>
            <p className="text-slate-300">
              Click the <strong>Install</strong> icon inside the address bar (or menu &rarr; <strong>Install FocusDrive</strong>).
            </p>
          </div>

          <div className={`rounded-xl border p-3.5 ${isIOS ? 'border-cyan-500/50 bg-cyan-950/20' : 'border-slate-800 bg-[#08101c]'}`}>
            <div className="font-semibold text-white mb-1">iPhone / iPad Safari</div>
            <p className="text-slate-300">
              Tap the <strong>Share</strong> button and choose <strong>Add to Home Screen</strong>.
            </p>
          </div>
        </div>

        <div className="pt-2 border-t border-slate-800 space-y-2">
          <a
            href="/FocusDrive-Android-Studio.zip"
            download="FocusDrive-Android-Studio.zip"
            className="w-full inline-flex items-center justify-center gap-2 rounded-xl border border-slate-600 bg-[#08101c] text-slate-100 font-medium py-2.5 px-4 text-xs hover:border-cyan-400 transition-colors min-h-[44px]"
          >
            <Download className="w-4 h-4 text-cyan-300 shrink-0" />
            <span>Download Android Studio Project (Kotlin / Compose .zip)</span>
          </a>
          <p className="text-[11px] text-slate-400 leading-relaxed">
            Tip: For the one-tap web install prompt, open the published HTTPS URL in its own browser tab outside an embedded preview.
          </p>
        </div>

        <button
          type="button"
          onClick={() => setShowGuide(false)}
          className="w-full rounded-xl bg-cyan-400 text-slate-950 font-display font-bold py-3 text-sm hover:bg-cyan-300 transition-colors min-h-[44px]"
        >
          Got it
        </button>
      </div>
    </div>
  ) : null;

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        className={
          variant === 'compact'
            ? 'inline-flex items-center justify-center gap-2 rounded-lg border border-cyan-500/50 bg-[#0d1726]/90 text-cyan-200 font-medium px-3.5 py-2 text-xs sm:text-sm hover:border-cyan-300 hover:text-white transition-colors min-h-[44px] whitespace-nowrap'
            : 'inline-flex items-center justify-center gap-2 rounded-xl bg-cyan-400 text-slate-950 font-display font-bold px-5 py-3 text-sm hover:bg-cyan-300 transition-colors min-h-[46px] whitespace-nowrap'
        }
      >
        <Download className="w-4 h-4 shrink-0" />
        <span>{isInstallable ? 'Install App' : 'Download App'}</span>
      </button>

      {modalNode && typeof document !== 'undefined' ? createPortal(modalNode, document.body) : null}
    </>
  );
};

export const OfflineBanner: React.FC = () => {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;

  return (
    <div
      role="status"
      className="fixed bottom-4 left-4 z-50 flex items-center gap-2 rounded-lg bg-amber-950/95 border border-amber-500/60 px-3 py-2 text-xs font-medium text-amber-100"
    >
      <WifiOff className="w-3.5 h-3.5 shrink-0" />
      <span>Offline mode — game mechanics and local history remain available</span>
    </div>
  );
};
