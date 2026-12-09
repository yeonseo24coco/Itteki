import { Fragment, useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { fetchAiUsage, LIMIT_EXCEEDED_MESSAGE, type AiUsage } from '../api/ai';
import { ChevronRight } from './Icons';
import Mei from './Mei';

/**
 * 오늘 사용량. 화면 진입 시 한 번 불러오고, 이후엔 각 AI 응답의 remaining으로 즉시 갱신한다.
 * usage가 null이면 아직 모르는 상태(칩 숨김).
 */
export function useAiUsage() {
  const [usage, setUsage] = useState<AiUsage | null>(null);

  const refresh = useCallback(() => {
    fetchAiUsage()
      .then(setUsage)
      .catch(() => undefined); // 칩이 없어도 기능은 쓸 수 있다
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const setRemaining = useCallback((remaining: number) => {
    setUsage((u) => (u ? { ...u, remaining, used: Math.max(0, u.limit - remaining) } : u));
  }, []);

  const markExhausted = useCallback(() => setRemaining(0), [setRemaining]);

  return { usage, refresh, setRemaining, markExhausted, exhausted: usage?.remaining === 0 };
}

/** 오늘 남은 횟수 칩 */
export function UsageChip({ usage }: { usage: AiUsage | null }) {
  if (!usage) return null;
  const empty = usage.remaining <= 0;
  return (
    <span className={`ai-usage ${empty ? 'empty' : ''}`} aria-live="polite">
      오늘 남은 횟수 <strong>{Math.max(0, usage.remaining)}</strong>/{usage.limit}
    </span>
  );
}

/** 하루 한도를 다 쓴 상태 — 졸린 메이 */
export function LimitNotice() {
  return (
    <div className="ai-limit" role="status">
      <Mei mood="sleepy" size={72} />
      <p>
        <strong>{LIMIT_EXCEEDED_MESSAGE}</strong>
        <small>횟수는 매일 자정에 다시 채워져요.</small>
      </p>
    </div>
  );
}

/** AI가 만든 글을 텍스트 그대로 보여 준다 (HTML 해석 없이 줄바꿈만 처리) */
export function PlainText({ text }: { text: string }) {
  const lines = text.split(/\r?\n/);
  return (
    <>
      {lines.map((line, i) => (
        <Fragment key={i}>
          {i > 0 && <br />}
          {line}
        </Fragment>
      ))}
    </>
  );
}

/** 입력 글자 수 */
export function CharCounter({ value, max }: { value: string; max: number }) {
  const over = value.length > max;
  return (
    <span className={`char-count ${over ? 'over' : ''}`} aria-live={over ? 'polite' : 'off'}>
      {value.length.toLocaleString()}/{max.toLocaleString()}
      {over && <span className="sr-only"> 글자 수를 넘었어요</span>}
    </span>
  );
}

export const AI_DISCLAIMER = 'AI 답변은 참고용이에요. 중요한 내용은 공식 안내를 꼭 확인하세요.';

export function AiDisclaimer() {
  return <p className="ai-disclaimer">{AI_DISCLAIMER}</p>;
}

/** 하위 화면 상단: 허브로 돌아가기 */
export function AiBackLink() {
  return (
    <Link to="/ai" className="ai-back">
      <span className="ai-back-chev" aria-hidden="true">
        <ChevronRight size={16} />
      </span>
      AI 도우미
    </Link>
  );
}
