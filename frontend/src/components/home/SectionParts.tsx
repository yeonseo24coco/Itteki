import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { ChevronRight } from '../Icons';

/** 회색 막대 스켈레톤. lines 줄, 마지막 줄은 짧게 */
export function Skeleton({ lines = 3, label }: { lines?: number; label: string }) {
  return (
    <div className="hm-skel" role="status" aria-label={`${label} 불러오는 중`}>
      {Array.from({ length: lines }, (_, i) => (
        <span key={i} className="hm-skel-line" style={{ width: i === lines - 1 ? '55%' : '100%' }} />
      ))}
    </div>
  );
}

/** 섹션 단위의 작은 에러 문구 + 다시 시도 */
export function SectionError({ what, onRetry }: { what: string; onRetry: () => void }) {
  return (
    <div className="hm-error" role="alert">
      <span>{what}을(를) 불러오지 못했어요.</span>
      <button type="button" className="hm-retry" onClick={onRetry}>
        다시 시도
      </button>
    </div>
  );
}

/** 카드 머리: 포인트색 eyebrow + 굵은 제목 (+ 오른쪽 보조 요소) */
export function CardHead({ id, eyebrow, title, aside }: { id: string; eyebrow: string; title: ReactNode; aside?: ReactNode }) {
  return (
    <div className="hm-head">
      <div>
        <p className="eyebrow">{eyebrow}</p>
        <h2 id={id} className="hm-title">
          {title}
        </h2>
      </div>
      {aside}
    </div>
  );
}

/** 카드 아래 "○○ >" 링크 */
export function MoreLink({ to, children }: { to: string; children: ReactNode }) {
  return (
    <Link to={to} className="hm-more">
      {children}
      <ChevronRight size={16} />
    </Link>
  );
}

/** 샘플 데이터 표시 뱃지 */
export function SampleBadge({ children = '샘플' }: { children?: ReactNode }) {
  return <span className="hm-sample">{children}</span>;
}
