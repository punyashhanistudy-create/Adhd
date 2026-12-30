import React, { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { Check, Copy, Download, ExternalLink, Loader2, WifiOff, X } from 'lucide-react';
import {
  ANDROID_ZIP_FILENAME,
  ANDROID_ZIP_URL,
  downloadAndroidProjectZip,
  formatKb,
} from '../utils/downloadAndroidProject';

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

type DownloadStatus = 'idle' | 'downloading' | 'success' | 'error';

export const PWAInstallButton: React.FC<{ variant?: 'compact' | 'full' }> = ({
  variant = 'full',
}) => {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);
  const [dlStatus, setDlStatus] = useState<DownloadStatus>('idle');
  const [dlMessage, setDlMessage] = useState<string>('');
  const [copied, setCopied] = useState(false);

  const handleOpenModal = async () => {
    setShowGuide(true);
  };

  const handleInstallPWA = async () => {
    if (isInstallable) {
      await install();
    }
  };

  const handleDownloadZip = async () => {
    setDlStatus('downloading');
    setDlMessage('Preparing FocusDrive-Android-Studio.zip...');
    try {
      const result = await downloadAndroidProjectZip();
      setDlStatus('success');
      setDlMessage(
        `Download started: ${result.filename} (${formatKb(result.sizeBytes)}, 61 files).`
      );
    } catch (err) {
      setDlStatus('error');
      setDlMessage(
        err instanceof Error
          ? err.message
          : 'Could not start download in this browser view. Try the direct link or open in Chrome.'
      );
    }
  };

  const handleCopyLink = async () => {
    try {
      const absoluteUrl = `${window.location.origin}${ANDROID_ZIP_URL}`;
      await navigator.clipboard.writeText(absoluteUrl);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2500);
    } catch {
      setCopied(false);
    }
  };

  const modalNode = showGuide ? (
    <div
      className="fixed inset-0 z-[100] flex items-center justify-center bg-black/80 p-4 overflow-y-auto"
      role="dialog"
      aria-modal="true"
      aria-label="Download FocusDrive"
      onClick={(e) => {
        if (e.target === e.currentTarget) setShowGuide(false);
      }}
    >
      <div className="w-full max-w-md rounded-2xl bg-[#0d1726] border border-slate-700 p-5 sm:p-6 space-y-4 text-left shadow-2xl my-auto">
        <div className="flex items-start justify-between gap-3">
          <div>
            <h3 className="font-display text-xl font-bold text-white">
              Download FocusDrive
            </h3>
            <p className="text-xs text-slate-400 mt-1 leading-relaxed">
              Save the native Android project archive or install the offline app on your phone.
            </p>
          </div>
          <button
            type="button"
            onClick={() => setShowGuide(false)}
            aria-label="Close download modal"
            className="rounded-lg p-1.5 text-slate-400 hover:text-white hover:bg-slate-800 transition-colors shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Primary Native Android Project ZIP Download */}
        <div className="rounded-xl border border-cyan-500/50 bg-cyan-950/20 p-4 space-y-3">
          <div>
            <div className="font-semibold text-sm text-white">
              Native Android Project v2.0 (Kotlin + Compose + Room)
            </div>
            <p className="text-[11px] text-slate-300 mt-1 leading-relaxed">
              Includes the Gradle 8.9 wrapper, Room database, everyday focus tools, isolated Research Mode, docs, and <code className="text-cyan-200">.github/workflows/build-android.yml</code> to build <strong className="text-white">app-debug.apk</strong> on GitHub or open in Android Studio.
            </p>
          </div>

          <button
            type="button"
            onClick={handleDownloadZip}
            disabled={dlStatus === 'downloading'}
            className="w-full inline-flex items-center justify-center gap-2 rounded-xl bg-cyan-400 text-slate-950 font-display font-bold py-3 px-4 text-sm hover:bg-cyan-300 disabled:opacity-70 transition-colors min-h-[46px]"
          >
            {dlStatus === 'downloading' ? (
              <Loader2 className="w-4 h-4 animate-spin shrink-0" />
            ) : dlStatus === 'success' ? (
              <Check className="w-4 h-4 shrink-0" />
            ) : (
              <Download className="w-4 h-4 shrink-0" />
            )}
            <span>
              {dlStatus === 'downloading'
                ? 'Preparing Download...'
                : dlStatus === 'success'
                  ? 'Download Again (.zip · 158 KB)'
                  : 'Download Android Project (.zip · 158 KB)'}
            </span>
          </button>

          {dlMessage && (
            <p
              role="status"
              className={`text-[11px] leading-relaxed ${
                dlStatus === 'error'
                  ? 'text-rose-300'
                  : dlStatus === 'success'
                    ? 'text-emerald-300'
                    : 'text-cyan-200'
              }`}
            >
              {dlMessage}
            </p>
          )}

          <div className="flex items-center gap-2 pt-1">
            <a
              href={ANDROID_ZIP_URL}
              download={ANDROID_ZIP_FILENAME}
              target="_blank"
              rel="noopener noreferrer"
              className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-600 bg-[#08101c] text-slate-200 text-[11px] font-medium py-2 px-3 hover:border-cyan-400 transition-colors min-h-[38px]"
            >
              <ExternalLink className="w-3.5 h-3.5 text-cyan-300 shrink-0" />
              <span>Direct link</span>
            </a>
            <button
              type="button"
              onClick={handleCopyLink}
              className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-600 bg-[#08101c] text-slate-200 text-[11px] font-medium py-2 px-3 hover:border-cyan-400 transition-colors min-h-[38px]"
            >
              {copied ? (
                <Check className="w-3.5 h-3.5 text-emerald-300 shrink-0" />
              ) : (
                <Copy className="w-3.5 h-3.5 text-cyan-300 shrink-0" />
              )}
              <span>{copied ? 'Link copied' : 'Copy link'}</span>
            </button>
          </div>
          <p className="text-[10px] text-slate-400 leading-relaxed">
            In an embedded preview? If the browser blocks downloads inside the frame, open this app in its own tab and click Download again.
          </p>
        </div>

        {/* Offline Web App Install */}
        <div className="space-y-2 text-xs text-slate-200 leading-relaxed pt-1 border-t border-slate-800">
          <div className="font-semibold text-white">Or install as an offline phone app</div>
          {isInstallable && !isInstalled && (
            <button
              type="button"
              onClick={handleInstallPWA}
              className="w-full inline-flex items-center justify-center gap-2 rounded-xl border border-emerald-500/60 bg-emerald-950/30 text-emerald-200 font-medium py-2.5 px-4 text-xs hover:bg-emerald-950/50 transition-colors min-h-[42px]"
            >
              <Download className="w-4 h-4 shrink-0" />
              <span>Install FocusDrive to Home Screen</span>
            </button>
          )}
          {isInstalled ? (
            <p className="text-[11px] text-emerald-300">
              Already installed on this device for offline training.
            </p>
          ) : (
            <div className="grid grid-cols-1 gap-2 text-[11px]">
              <div className={`rounded-lg border px-3 py-2 ${!isIOS ? 'border-slate-700 bg-[#08101c]' : 'border-slate-800 bg-[#08101c]/70'}`}>
                <strong className="text-white">Android Chrome:</strong> Menu (<strong>&#8942;</strong>) &rarr; <strong>Install app</strong> / <strong>Add to Home screen</strong>
              </div>
              <div className={`rounded-lg border px-3 py-2 ${isIOS ? 'border-slate-700 bg-[#08101c]' : 'border-slate-800 bg-[#08101c]/70'}`}>
                <strong className="text-white">iPhone Safari:</strong> <strong>Share</strong> &rarr; <strong>Add to Home Screen</strong>
              </div>
            </div>
          )}
        </div>

        <button
          type="button"
          onClick={() => setShowGuide(false)}
          className="w-full rounded-xl border border-slate-700 bg-[#08101c] text-slate-200 font-medium py-2.5 text-sm hover:border-slate-500 transition-colors min-h-[42px]"
        >
          Close
        </button>
      </div>
    </div>
  ) : null;

  return (
    <>
      <button
        type="button"
        onClick={handleOpenModal}
        className={
          variant === 'compact'
            ? 'inline-flex items-center justify-center gap-2 rounded-lg border border-cyan-500/50 bg-[#0d1726]/90 text-cyan-200 font-medium px-3.5 py-2 text-xs sm:text-sm hover:border-cyan-300 hover:text-white transition-colors min-h-[44px] whitespace-nowrap'
            : 'inline-flex items-center justify-center gap-2 rounded-xl bg-cyan-400 text-slate-950 font-display font-bold px-5 py-3 text-sm hover:bg-cyan-300 transition-colors min-h-[46px] whitespace-nowrap'
        }
      >
        <Download className="w-4 h-4 shrink-0" />
        <span>{isInstallable ? 'Install / Download' : 'Download App'}</span>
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
