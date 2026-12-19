const TIKTOK_HANDLE = '@rafaaudio73';
const TIKTOK_URL = 'https://www.tiktok.com/@rafaaudio73';

export function CreatorCredit() {
  return (
    <div className="relative flex-1 min-h-[132px] sm:min-h-[160px] rounded overflow-hidden border border-indigo-900/60 bg-[#090d1b] flex flex-col items-center justify-center gap-2 sm:gap-3 px-3 py-4 text-center">
      {/* Subtle decorative spectrum top line */}
      <div className="spectrum-bar absolute top-0 inset-x-0 h-[2px] opacity-80" aria-hidden="true" />

      {/* Minimal audio emblem */}
      <div
        className="w-9 h-9 sm:w-11 sm:h-11 rounded-md bg-[#11162a] border border-indigo-800/60 flex items-center justify-center shadow-[0_0_18px_rgba(56,189,248,0.18)]"
        aria-hidden="true"
      >
        <svg viewBox="0 0 24 24" className="w-5 h-5 sm:w-6 sm:h-6" fill="none">
          <rect x="3" y="10" width="2.4" height="4" rx="1.2" fill="#ff4d6d" />
          <rect x="7.4" y="6" width="2.4" height="12" rx="1.2" fill="#ff8c3b" />
          <rect x="11.8" y="4" width="2.4" height="16" rx="1.2" fill="#2dd4bf" />
          <rect x="16.2" y="7.5" width="2.4" height="9" rx="1.2" fill="#38bdf8" />
          <rect x="20.2" y="10.5" width="1.8" height="3" rx="0.9" fill="#c084fc" />
        </svg>
      </div>

      <div className="flex flex-col items-center gap-0.5">
        <span className="font-mono text-[8.5px] sm:text-[9.5px] uppercase tracking-[0.18em] text-slate-500">
          Pembuat Aplikasi
        </span>
        <span className="text-base sm:text-xl font-bold tracking-tight spectrum-text leading-tight">
          Rafa Audio
        </span>
      </div>

      <a
        href={TIKTOK_URL}
        target="_blank"
        rel="noopener noreferrer"
        aria-label={`Akun TikTok ${TIKTOK_HANDLE}`}
        className="inline-flex items-center gap-1.5 px-2.5 sm:px-3 py-1 rounded bg-[#11162a] hover:bg-[#1a2240] border border-indigo-800/70 hover:border-[#2dd4bf]/70 text-slate-200 hover:text-white font-mono text-[10px] sm:text-xs font-medium transition-colors whitespace-nowrap focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2dd4bf]"
      >
        <svg
          viewBox="0 0 24 24"
          className="w-3 h-3 sm:w-3.5 sm:h-3.5 text-[#2dd4bf] shrink-0"
          fill="currentColor"
          aria-hidden="true"
        >
          <path d="M16.6 5.82A4.28 4.28 0 0 1 15.54 3h-3.09v12.4a2.59 2.59 0 0 1-2.59 2.5 2.59 2.59 0 0 1-2.59-2.59 2.59 2.59 0 0 1 3.36-2.48V9.66a5.69 5.69 0 0 0-.77-.05A5.68 5.68 0 0 0 4.18 15.3 5.68 5.68 0 0 0 9.86 21a5.68 5.68 0 0 0 5.68-5.68V9.01a7.35 7.35 0 0 0 4.28 1.37V7.3a4.29 4.29 0 0 1-3.22-1.48Z" />
        </svg>
        <span>{TIKTOK_HANDLE}</span>
      </a>
    </div>
  );
}
