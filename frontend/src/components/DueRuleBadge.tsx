import { useId, useState } from 'react';

/** http/https 주소만 링크로 허용 */
export function safeUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  try {
    const u = new URL(url);
    return u.protocol === 'http:' || u.protocol === 'https:' ? u.href : null;
  } catch {
    return null;
  }
}

function ExternalIcon() {
  return (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M14 4h6v6" />
      <path d="M20 4l-9 9" />
      <path d="M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5" />
    </svg>
  );
}

/** "공식 기한" / "권장 일정" 뱃지. 권장 일정은 ? 버튼으로 보조 문구를 펼친다(터치 가능) */
export function DueRuleBadge({ official, explain = false }: { official: boolean; explain?: boolean }) {
  const [open, setOpen] = useState(false);
  const id = useId();
  return (
    <>
      <span className={`rule-badge ${official ? 'official' : 'recommended'}`}>{official ? '공식 기한' : '권장 일정'}</span>
      {explain && !official && (
        <>
          <button
            type="button"
            className="rule-help"
            aria-expanded={open}
            aria-controls={id}
            aria-label="권장 일정이 뭐예요?"
            onClick={() => setOpen((v) => !v)}
          >
            ?
          </button>
          {open && (
            <span id={id} className="rule-note" role="note">
              공식 기한이 아니라 준비를 돕는 권장 일정이에요
            </span>
          )}
        </>
      )}
    </>
  );
}

export function SourceLink({ url }: { url: string | null | undefined }) {
  const href = safeUrl(url);
  if (!href) return null;
  return (
    <a className="source-link" href={href} target="_blank" rel="noopener noreferrer">
      출처 <ExternalIcon />
      <span className="sr-only">(새 탭에서 열려요)</span>
    </a>
  );
}
