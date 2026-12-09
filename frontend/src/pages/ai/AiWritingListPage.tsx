import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { ApiError } from '../../api/client';
import { fetchWritings, WRITING_TYPE_LABELS, type WritingSummary, type WritingType } from '../../api/ai';
import { AiBackLink, AiDisclaimer, UsageChip, useAiUsage } from '../../components/AiParts';
import { ChevronRight, PenIcon, PlusIcon } from '../../components/Icons';
import Mei from '../../components/Mei';

const TYPE_HINTS: Record<WritingType, string> = {
  REASON_LETTER: '왜 이 비자가 필요한지 설명하는 글',
  ACTIVITY_PLAN: '일본에서 무엇을 할지 적는 글',
};

function formatDate(iso: string) {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, '0')}.${String(d.getDate()).padStart(2, '0')}`;
}

export default function AiWritingListPage() {
  const navigate = useNavigate();
  const { usage } = useAiUsage();
  const [writings, setWritings] = useState<WritingSummary[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [choosing, setChoosing] = useState(false);
  const [type, setType] = useState<WritingType>('REASON_LETTER');

  useEffect(() => {
    fetchWritings()
      .then(setWritings)
      .catch((err) => {
        setError(err instanceof ApiError ? err.message : '초안을 불러오지 못했어요.');
        setWritings([]);
      });
  }, []);

  function create() {
    // 서버에는 첫 저장 때 만든다 (빈 글은 저장하지 않음)
    navigate(`/ai/writing/new?type=${type}`);
  }

  return (
    <section className="ai-page">
      <AiBackLink />
      <div className="page-head ai-head">
        <div>
          <h1 className="headline sm">
            이유서·계획서 <em>첨삭</em>
          </h1>
          <p className="page-sub">초안을 쓰고 메이에게 보여 주면 잘한 점과 고칠 점을 알려 줘요.</p>
          <div className="ai-head-meta">
            <UsageChip usage={usage} />
          </div>
        </div>
        <Mei mood="happy" size={72} className="page-head-mei" />
      </div>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      {choosing ? (
        <section className="card" aria-labelledby="new-writing-title">
          <h2 id="new-writing-title" className="section-title">
            어떤 글을 쓸까요?
          </h2>
          <div className="choice-list ai-type-choice" role="radiogroup" aria-labelledby="new-writing-title">
            {(Object.keys(WRITING_TYPE_LABELS) as WritingType[]).map((t) => (
              <label key={t} className={`choice ${type === t ? 'selected' : ''}`}>
                <input type="radio" name="writing-type" checked={type === t} onChange={() => setType(t)} />
                <span className="choice-text">
                  <small>{TYPE_HINTS[t]}</small>
                  <strong>{WRITING_TYPE_LABELS[t]}</strong>
                </span>
                <span className="choice-mark" aria-hidden="true" />
              </label>
            ))}
          </div>
          <div className="ai-actions">
            <button type="button" className="text-btn" onClick={() => setChoosing(false)}>
              취소
            </button>
            <button type="button" className="btn" onClick={create}>
              <span>쓰기 시작</span>
              <ChevronRight />
            </button>
          </div>
        </section>
      ) : (
        <button type="button" className="btn btn-block" onClick={() => setChoosing(true)}>
          <span>
            <PlusIcon size={18} /> 새로 쓰기
          </span>
          <ChevronRight />
        </button>
      )}

      <h2 className="section-title ai-list-title">내 초안</h2>
      {writings === null ? (
        <p className="loading">불러오는 중…</p>
      ) : writings.length === 0 ? (
        !error && (
          <div className="card empty-state">
            <Mei mood="sleepy" size={110} />
            <h2 className="card-title">아직 쓴 글이 없어요</h2>
            <p className="card-sub">‘새로 쓰기’를 눌러 이유서나 계획서 초안을 시작해 보세요.</p>
          </div>
        )
      ) : (
        <section className="card menu-card">
          <ul className="menu-list">
            {writings.map((w) => (
              <li key={w.id}>
                <Link to={`/ai/writing/${w.id}`} className="menu-item">
                  <span className="menu-icon">
                    <PenIcon />
                  </span>
                  <span className="menu-text">
                    <small>
                      {w.writingTypeLabel} · {w.revision}번째 버전 · {formatDate(w.updatedAt)}
                    </small>
                    <strong>{w.title || '제목 없는 초안'}</strong>
                  </span>
                  {w.reviewed && <span className="badge done">첨삭 완료</span>}
                  <span className="chev">
                    <ChevronRight />
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      <AiDisclaimer />
    </section>
  );
}
