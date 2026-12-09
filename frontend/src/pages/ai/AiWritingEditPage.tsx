import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router';
import {
  AI_LIMITS,
  aiErrorMessage,
  createWriting,
  fetchWriting,
  isLimitExceeded,
  reviewWriting,
  updateWriting,
  WRITING_TYPE_LABELS,
  type Writing,
  type WritingFeedback,
  type WritingType,
} from '../../api/ai';
import { ApiError } from '../../api/client';
import { fetchMyVisas } from '../../api/visas';
import { AiBackLink, AiDisclaimer, CharCounter, LimitNotice, PlainText, UsageChip, useAiUsage } from '../../components/AiParts';
import { CheckIcon, ChevronRight } from '../../components/Icons';
import Mei from '../../components/Mei';

function isWritingType(v: string | null): v is WritingType {
  return v === 'REASON_LETTER' || v === 'ACTIVITY_PLAN';
}

const PLACEHOLDERS: Record<WritingType, string> = {
  REASON_LETTER: '예) 저는 일본의 지역 문화를 직접 경험하고 싶어 워킹홀리데이를 신청합니다…',
  ACTIVITY_PLAN: '예) 입국 후 1~3개월: 도쿄에서 어학 공부와 아르바이트를 병행하며…',
};

function FeedbackView({ feedback }: { feedback: WritingFeedback }) {
  return (
    <div className="feedback">
      <section className="card feedback-summary">
        <div className="feedback-head">
          <Mei mood="cheer" size={56} />
          <h2 className="section-title">메이의 첨삭 결과</h2>
        </div>
        <p>
          <PlainText text={feedback.summary} />
        </p>
      </section>

      {feedback.strengths.length > 0 && (
        <section className="card" aria-labelledby="fb-strengths">
          <h3 id="fb-strengths" className="feedback-title">
            잘한 점
          </h3>
          <ul className="feedback-strengths">
            {feedback.strengths.map((s, i) => (
              <li key={i}>
                <span className="feedback-check">
                  <CheckIcon size={14} />
                </span>
                <span>
                  <PlainText text={s} />
                </span>
              </li>
            ))}
          </ul>
        </section>
      )}

      {feedback.improvements.length > 0 && (
        <section aria-labelledby="fb-improvements">
          <h3 id="fb-improvements" className="feedback-title standalone">
            고칠 점
          </h3>
          <ul className="feedback-improvements">
            {feedback.improvements.map((imp, i) => (
              <li key={i} className="improve-card">
                <p className="improve-point">
                  <PlainText text={imp.point} />
                </p>
                <p className="improve-suggestion">
                  <span className="improve-arrow" aria-hidden="true">
                    →
                  </span>
                  <span>
                    <span className="sr-only">제안: </span>
                    <PlainText text={imp.suggestion} />
                  </span>
                </p>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

export default function AiWritingEditPage() {
  const { id: idParam } = useParams();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { usage, refresh: refreshUsage, markExhausted, exhausted } = useAiUsage();

  const isNew = idParam === 'new';
  const newType: WritingType = isWritingType(searchParams.get('type')) ? (searchParams.get('type') as WritingType) : 'REASON_LETTER';
  const numericId = isNew ? null : Number(idParam);

  /** null = 불러오는 중 (새 글은 바로 빈 상태) */
  const [writing, setWriting] = useState<Writing | null>(null);
  const [content, setContent] = useState('');
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [reviewing, setReviewing] = useState(false);
  const [savedNote, setSavedNote] = useState(false);
  const [limitHit, setLimitHit] = useState(false);
  const [visaId, setVisaId] = useState<number | undefined>(undefined);

  useEffect(() => {
    if (isNew) {
      fetchMyVisas()
        .then((list) => setVisaId(list[0]?.id))
        .catch(() => undefined);
      return;
    }
    if (!numericId || !Number.isInteger(numericId)) {
      setLoadError('글을 찾을 수 없어요.');
      return;
    }
    let cancelled = false;
    fetchWriting(numericId)
      .then((w) => {
        if (cancelled) return;
        setWriting(w);
        setContent(w.content);
      })
      .catch((err) => {
        if (cancelled) return;
        setLoadError(err instanceof ApiError && err.status === 404 ? '글을 찾을 수 없어요.' : '글을 불러오지 못했어요.');
      });
    return () => {
      cancelled = true;
    };
  }, [isNew, numericId]);

  const type: WritingType = writing?.writingType ?? newType;
  const typeLabel = writing?.writingTypeLabel ?? WRITING_TYPE_LABELS[newType];
  const dirty = writing ? content !== writing.content : content.trim().length > 0;
  const tooLong = content.length > AI_LIMITS.writing;
  const blank = content.trim().length === 0;
  const busy = saving || reviewing;

  // 저장하지 않은 변경이 있으면 새로고침·닫기 전에 확인
  useEffect(() => {
    if (!dirty) return;
    const handler = (e: BeforeUnloadEvent) => {
      e.preventDefault();
    };
    window.addEventListener('beforeunload', handler);
    return () => window.removeEventListener('beforeunload', handler);
  }, [dirty]);

  /** 저장된 글을 돌려준다. 실패하면 null */
  async function save(): Promise<Writing | null> {
    if (blank || tooLong) return null;
    setSaving(true);
    setError(null);
    try {
      const saved = writing ? await updateWriting(writing.id, content) : await createWriting(type, content, visaId);
      setWriting(saved);
      setContent(saved.content);
      if (!writing) navigate(`/ai/writing/${saved.id}`, { replace: true });
      setSavedNote(true);
      window.setTimeout(() => setSavedNote(false), 2000);
      return saved;
    } catch (err) {
      setError(err instanceof ApiError ? aiErrorMessage(err) : '저장하지 못했어요. 잠시 후 다시 시도해 주세요.');
      return null;
    } finally {
      setSaving(false);
    }
  }

  async function review() {
    if (blank || tooLong || exhausted) return;
    let target = writing;
    if (!target || dirty) {
      target = await save();
      if (!target) return;
    }
    setReviewing(true);
    setError(null);
    try {
      const res = await reviewWriting(target.id);
      setWriting(res);
      setContent(res.content);
      // 첨삭 응답에는 remaining이 없어 사용량을 다시 불러온다
      refreshUsage();
    } catch (err) {
      if (isLimitExceeded(err)) {
        markExhausted();
        setLimitHit(true);
      }
      setError(aiErrorMessage(err));
    } finally {
      setReviewing(false);
    }
  }

  if (loadError) {
    return (
      <section className="ai-page">
        <AiBackLink />
        <div className="card empty-state">
          <Mei mood="worried" size={110} />
          <h2 className="card-title">{loadError}</h2>
          <Link to="/ai/writing" className="btn">
            <span>내 초안 목록</span>
            <ChevronRight />
          </Link>
        </div>
      </section>
    );
  }

  if (!isNew && writing === null) {
    return (
      <section className="ai-page">
        <AiBackLink />
        <p className="loading">불러오는 중…</p>
      </section>
    );
  }

  const feedback = writing?.feedback ?? null;
  const blocked = exhausted || limitHit;

  return (
    <section className="ai-page ai-writing">
      <div className="ai-crumbs">
        <AiBackLink />
        <Link to="/ai/writing" className="ai-back">
          내 초안
        </Link>
      </div>

      <div className="page-head ai-head">
        <div>
          <p className="eyebrow">
            {typeLabel}
            {writing && <span className="tag">{writing.revision}번째 버전</span>}
          </p>
          <h1 className="headline sm">
            <em>{typeLabel}</em> 쓰기
          </h1>
          <div className="ai-head-meta">
            <UsageChip usage={usage} />
          </div>
        </div>
        <Mei mood={feedback ? 'cheer' : 'happy'} size={64} className="page-head-mei" />
      </div>

      <div className="card writing-card">
        <label htmlFor="writing-content" className="writing-label">
          <span>본문</span>
          <CharCounter value={content} max={AI_LIMITS.writing} />
        </label>
        <textarea
          id="writing-content"
          className="writing-textarea"
          value={content}
          placeholder={PLACEHOLDERS[type]}
          disabled={reviewing}
          onChange={(e) => setContent(e.target.value)}
        />
        {feedback && <p className="hint writing-note">글을 수정해서 저장하면 지금 첨삭 결과는 사라져요.</p>}
        {tooLong && (
          <p className="error small" role="alert">
            {AI_LIMITS.writing.toLocaleString()}자까지 쓸 수 있어요.
          </p>
        )}
        <div className="writing-actions">
          <span className="writing-status" aria-live="polite">
            {saving ? '저장하는 중…' : savedNote ? '저장했어요' : dirty ? '저장하지 않은 변경이 있어요' : ''}
          </span>
          <button type="button" className="btn btn-secondary btn-sm" disabled={busy || !dirty || blank || tooLong} onClick={() => void save()}>
            저장
          </button>
          <button type="button" className="btn btn-sm" disabled={busy || blank || tooLong || blocked} onClick={review}>
            {reviewing ? '첨삭하는 중…' : '메이에게 첨삭 받기'}
          </button>
        </div>
      </div>

      {error && !blocked && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {blocked && <LimitNotice />}

      {reviewing && (
        <div className="chat-empty" role="status">
          <Mei mood="happy" size={72} />
          <p>
            <strong>메이가 꼼꼼히 읽는 중…</strong>
            <small>조금만 기다려 주세요.</small>
          </p>
        </div>
      )}

      {!reviewing && feedback && <FeedbackView feedback={feedback} />}

      <AiDisclaimer />
    </section>
  );
}
