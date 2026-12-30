export const ANDROID_ZIP_URL = '/FocusDrive-Android-Studio.zip';
export const ANDROID_ZIP_FILENAME = 'FocusDrive-Android-Studio.zip';

/** Verifies the first two bytes match the PK ZIP local file header signature. */
export function isZipMagicBytes(bytes: Uint8Array): boolean {
  return bytes.length >= 4 && bytes[0] === 0x50 && bytes[1] === 0x4b;
}

const BASE64_CHARS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';

/** Decodes a standard base64 string into a raw Uint8Array without external libraries. */
export function decodeBase64ToBytes(base64: string): Uint8Array {
  const clean = base64.replace(/\s+/g, '');
  if (typeof atob === 'function') {
    const binary = atob(clean);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    return bytes;
  }
  const len = clean.length;
  const padding = clean.endsWith('==') ? 2 : clean.endsWith('=') ? 1 : 0;
  const out = new Uint8Array((len * 3) / 4 - padding);
  let p = 0;
  for (let i = 0; i < len; i += 4) {
    const a = BASE64_CHARS.indexOf(clean[i]);
    const b = BASE64_CHARS.indexOf(clean[i + 1]);
    const c = clean[i + 2] === '=' ? 0 : BASE64_CHARS.indexOf(clean[i + 2]);
    const d = clean[i + 3] === '=' ? 0 : BASE64_CHARS.indexOf(clean[i + 3]);
    const n = (a << 18) | (b << 12) | (c << 6) | d;
    out[p++] = (n >> 16) & 0xff;
    if (p < out.length) out[p++] = (n >> 8) & 0xff;
    if (p < out.length) out[p++] = n & 0xff;
  }
  return out;
}

export interface DownloadResult {
  source: 'server' | 'bundled';
  sizeBytes: number;
  filename: string;
}

/**
 * Downloads the authentic FocusDrive Android Studio project archive.
 * First attempts fetching /FocusDrive-Android-Studio.zip and validates ZIP magic bytes.
 * If the host returns 404, an auth redirect HTML page, or a Service Worker fallback,
 * transparently falls back to the lazy-loaded bundled copy of the exact same ZIP bytes.
 */
export async function fetchAndroidProjectZipBlob(): Promise<{ blob: Blob } & DownloadResult> {
  try {
    const res = await fetch(ANDROID_ZIP_URL, {
      cache: 'no-store',
      credentials: 'same-origin',
    });
    if (res.ok) {
      const buffer = await res.arrayBuffer();
      const bytes = new Uint8Array(buffer);
      if (isZipMagicBytes(bytes)) {
        return {
          blob: new Blob([bytes], { type: 'application/zip' }),
          source: 'server',
          sizeBytes: bytes.byteLength,
          filename: ANDROID_ZIP_FILENAME,
        };
      }
    }
  } catch {
    // Fall through to bundled authentic ZIP bytes
  }

  const mod = await import('../data/androidProjectZip');
  const bytes = decodeBase64ToBytes(mod.ANDROID_ZIP_BASE64);
  if (!isZipMagicBytes(bytes)) {
    throw new Error('Bundled Android project archive failed integrity verification.');
  }
  const copy = new ArrayBuffer(bytes.byteLength);
  new Uint8Array(copy).set(bytes);
  return {
    blob: new Blob([copy], { type: 'application/zip' }),
    source: 'bundled',
    sizeBytes: bytes.byteLength,
    filename: mod.ANDROID_ZIP_FILENAME,
  };
}

export async function downloadAndroidProjectZip(): Promise<DownloadResult> {
  const { blob, source, sizeBytes, filename } = await fetchAndroidProjectZipBlob();
  const url = URL.createObjectURL(blob);
  try {
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    link.rel = 'noopener';
    link.style.display = 'none';
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  } finally {
    // Give mobile Chrome and desktop browsers ample time to start reading the blob URL
    window.setTimeout(() => URL.revokeObjectURL(url), 15000);
  }
  return { source, sizeBytes, filename };
}

export function formatKb(bytes: number): string {
  return `${Math.max(1, Math.round(bytes / 1024))} KB`;
}
