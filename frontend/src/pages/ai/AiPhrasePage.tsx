import { useState, type FormEvent } from 'react';
import { AI_LIMITS, aiErrorMessage, generatePhrase, isLimitExceeded, type GeneratedPhrase } from '../../api/ai';
import { AiBackLink, AiDisclaimer, CharCounter, LimitNotice, PlainText, UsageChip, useAiUsage } from '../../components/AiParts';
import { ChevronRight, SpeakerIcon } from '../../components/Icons';
import Mei from '../../components/Mei';
import { useJapaneseSpeech } from '../../hooks/useJapaneseSpeech';

/** 결과 카드는 한 장이라 듣기 상태 id는 고정값 */
const SPEAK_ID = 1;

export default function AiPhrasePage() {
  const { usage, setRemaining, markExhausted, exhausted } = useAiUsage();
  const speech = useJapaneseSpeech();

  const [situation, setSituation] = useState('');
  const [result, setResult] = useState<{ situation: string; phrase: GeneratedPhrase } | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [limitHit, setLimitHit] = useState(false);

  const trimmed = situation.trim();
  const tooLong = situation.length > AI_LIMITS.situation;
  const blocked = exhausted || limitHit;

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!trimmed || tooLong || loading || blocked) return;
    speech.stop();
    setLoading(true);
    setError(null);
    try {
      const phrase = await generatePhrase(trimmed);
      setRemaining(phrase.remaining);
      setResult({ situation: trimmed, phrase });
    } catch (err) {
      if (isLimitExceeded(err)) {
        markExhausted();
        setLimitHit(true);
      } else {
        setError(aiErrorMessage(err));
      }
    } finally {
      setLoading(false);
    }
  }

  const p = result?.phrase;

  return (
    <section className="ai-page">
      <AiBackLink />
      <div className="page-head ai-head">
        <div>
          <h1 className="headline sm">
            상황별 <em>일본어</em> 만들기
          </h1>
          <p className="page-sub">하고 싶은 말을 한국어로 적으면 메이가 자연스러운 일본어로 바꿔 줘요.</p>
          <div className="ai-head-meta">
            <UsageChip usage={usage} />
          </div>
        </div>
        <Mei mood="happy" size={72} sparkles className="page-head-mei" />
      </div>

      <form className="card form" onSubmit={submit}>
        <label htmlFor="ai-situation" className="writing-label">
          <span>어떤 상황인가요?</span>
          <CharCounter value={situation} max={AI_LIMITS.situation} />
        </label>
        <textarea
          id="ai-situation"
          className="ai-textarea"
          rows={3}
          value={situation}
          placeholder="집주인에게 보일러가 고장났다고 말하고 싶어요"
          disabled={blocked}
          onChange={(e) => setSituation(e.target.value)}
        />
        <button type="submit" className="btn btn-block" disabled={!trimmed || tooLong || loading || blocked}>
          <span>{loading ? '메이가 만드는 중…' : '일본어로 만들기'}</span>
          <ChevronRight />
        </button>
      </form>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {blocked && <LimitNotice />}

      {p && result && (
        <div className="ai-phrase-result" aria-live="polite">
          <article className="phrase-card">
            <div className="phrase-body">
              <p className="phrase-situation">{result.situation}</p>
              <p className="phrase-ja" lang="ja">
                {p.japanese}
              </p>
              {p.reading && (
                <p className="phrase-reading" lang="ja">
                  {p.reading}
                </p>
              )}
              <p className="phrase-ko">{p.korean}</p>
              {p.note && (
                <p className="ai-phrase-note">
                  <PlainText text={p.note} />
                </p>
              )}
            </div>
            {speech.supported && (
              <div className="phrase-actions">
                <button
                  type="button"
                  className={`icon-btn speak ${speech.speakingId === SPEAK_ID ? 'on' : ''}`}
                  aria-label={speech.speakingId === SPEAK_ID ? '듣기 멈추기' : '일본어로 듣기'}
                  onClick={() => (speech.speakingId === SPEAK_ID ? speech.stop() : speech.speak(SPEAK_ID, p.japanese))}
                >
                  <SpeakerIcon size={22} />
                </button>
              </div>
            )}
          </article>
          {p.cached && <p className="ai-cached">저장된 답변이라 횟수가 차감되지 않았어요</p>}
        </div>
      )}

      <AiDisclaimer />
    </section>
  );
}
