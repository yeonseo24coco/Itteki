import { useEffect, useLayoutEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { useSearchParams } from 'react-router';
import {
  AI_LIMITS,
  aiErrorMessage,
  askQuestion,
  fetchQnaHistory,
  isLimitExceeded,
  safeHttpUrl,
  type AiSource,
} from '../../api/ai';
import { fetchMyVisas, type UserVisa } from '../../api/visas';
import { AiBackLink, AiDisclaimer, CharCounter, LimitNotice, PlainText, UsageChip, useAiUsage } from '../../components/AiParts';
import { SendIcon } from '../../components/Icons';
import Mei from '../../components/Mei';

interface Message {
  /** 서버 기록 id, 아직 전송 중이면 음수 임시 키 */
  key: number;
  question: string;
  answer: string | null;
  answerable: boolean;
  sources: AiSource[];
  pending: boolean;
  error: string | null;
}

const EXAMPLES = [
  '재류카드는 입국하고 언제 받을 수 있어요?',
  '전입신고는 며칠 안에 해야 하나요?',
  '워킹홀리데이로 아르바이트를 여러 개 해도 되나요?',
];

const PAGE_SIZE = 20;
let tempKey = -1;

function SourceChips({ sources }: { sources: AiSource[] }) {
  if (sources.length === 0) return null;
  return (
    <ul className="ai-sources" aria-label="출처">
      {sources.map((s) => {
        const href = safeHttpUrl(s.url);
        return (
          <li key={s.id}>
            {href ? (
              <a href={href} target="_blank" rel="noopener noreferrer" className="ai-source">
                {s.title}
                <span className="sr-only"> (새 탭에서 열림)</span>
              </a>
            ) : (
              <span className="ai-source">{s.title}</span>
            )}
          </li>
        );
      })}
    </ul>
  );
}

export default function AiQnaPage() {
  const [searchParams] = useSearchParams();
  const { usage, setRemaining, markExhausted, exhausted } = useAiUsage();

  const [messages, setMessages] = useState<Message[]>([]);
  /** 불러온 history 페이지 수, null이면 첫 페이지를 불러오는 중 */
  const [loadedPages, setLoadedPages] = useState<number | null>(null);
  const [hasMore, setHasMore] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [historyError, setHistoryError] = useState<string | null>(null);

  const [visas, setVisas] = useState<UserVisa[]>([]);
  const [visaId, setVisaId] = useState<number | null>(null);

  const [input, setInput] = useState(() => (searchParams.get('q') ?? '').slice(0, AI_LIMITS.question));
  const [sending, setSending] = useState(false);
  const [limitHit, setLimitHit] = useState(false);

  const inputRef = useRef<HTMLTextAreaElement>(null);
  /** 이전 대화를 위에 붙일 때 스크롤 위치 유지용 */
  const keepScroll = useRef<number | null>(null);
  const scrollToEnd = useRef(false);

  useEffect(() => {
    fetchMyVisas()
      .then((list) => {
        setVisas(list);
        if (list.length > 0) setVisaId(list[0].id); // 홈과 같은 기준: 첫 번째가 최근 비자
      })
      .catch(() => undefined); // 비자 없이도 질문할 수 있다
  }, []);

  useEffect(() => {
    let cancelled = false;
    fetchQnaHistory(0, PAGE_SIZE)
      .then((page) => {
        if (cancelled) return;
        // 서버는 최신순 → 화면은 오래된 것이 위
        setMessages((cur) => [...page.items.map(fromHistory).reverse(), ...cur]);
        setHasMore(page.hasNext);
        setLoadedPages(1);
        scrollToEnd.current = true;
      })
      .catch(() => {
        if (cancelled) return;
        setHistoryError('이전 대화를 불러오지 못했어요.');
        setLoadedPages(0);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (searchParams.get('q')) inputRef.current?.focus();
    // 첫 진입 때만
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useLayoutEffect(() => {
    if (keepScroll.current !== null) {
      const diff = document.documentElement.scrollHeight - keepScroll.current;
      window.scrollBy(0, diff);
      keepScroll.current = null;
    } else if (scrollToEnd.current) {
      window.scrollTo(0, document.documentElement.scrollHeight);
      scrollToEnd.current = false;
    }
  }, [messages]);

  async function loadMore() {
    if (loadedPages === null || loadingMore) return;
    setLoadingMore(true);
    try {
      const page = await fetchQnaHistory(loadedPages, PAGE_SIZE);
      keepScroll.current = document.documentElement.scrollHeight;
      setMessages((cur) => {
        const known = new Set(cur.map((m) => m.key));
        return [...page.items.filter((it) => !known.has(it.id)).map(fromHistory).reverse(), ...cur];
      });
      setHasMore(page.hasNext);
      setLoadedPages(loadedPages + 1);
    } catch {
      setHistoryError('이전 대화를 불러오지 못했어요.');
    } finally {
      setLoadingMore(false);
    }
  }

  async function send(e?: FormEvent) {
    e?.preventDefault();
    const question = input.trim();
    if (!question || sending || question.length > AI_LIMITS.question || exhausted) return;

    const key = tempKey--;
    setMessages((cur) => [
      ...cur,
      { key, question, answer: null, answerable: true, sources: [], pending: true, error: null },
    ]);
    setInput('');
    setSending(true);
    scrollToEnd.current = true;
    try {
      const res = await askQuestion(question, visaId ?? undefined);
      setRemaining(res.remaining);
      scrollToEnd.current = true;
      setMessages((cur) =>
        cur.map((m) =>
          m.key === key
            ? { key: res.historyId, question, answer: res.answer, answerable: res.answerable, sources: res.sources, pending: false, error: null }
            : m,
        ),
      );
    } catch (err) {
      if (isLimitExceeded(err)) {
        markExhausted();
        setLimitHit(true);
      }
      setMessages((cur) =>
        cur.map((m) => (m.key === key ? { ...m, pending: false, error: aiErrorMessage(err) } : m)),
      );
      setInput((cur) => cur || question); // 다시 보내기 쉽게 되돌려 둔다
    } finally {
      setSending(false);
    }
  }

  function handleKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    // Enter 전송, Shift+Enter 줄바꿈 (한글 조합 중 Enter는 무시)
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      void send();
    }
  }

  function pickExample(q: string) {
    setInput(q);
    inputRef.current?.focus();
  }

  const tooLong = input.length > AI_LIMITS.question;
  const blocked = exhausted || limitHit;
  const empty = loadedPages !== null && messages.length === 0;

  return (
    <section className="ai-page ai-qna">
      <AiBackLink />
      <div className="page-head ai-head">
        <div>
          <h1 className="headline sm">
            비자 <em>Q&amp;A</em>
          </h1>
          <div className="ai-head-meta">
            <UsageChip usage={usage} />
          </div>
        </div>
        <Mei mood="happy" size={72} className="page-head-mei" />
      </div>

      {visas.length > 0 && (
        <label className="visa-select ai-visa">
          <span className="sr-only">질문할 비자</span>
          <select value={visaId ?? ''} onChange={(e) => setVisaId(e.target.value ? Number(e.target.value) : null)}>
            {visas.map((v) => (
              <option key={v.id} value={v.id}>
                {v.countryName} {v.visaTypeName} 기준으로 답변
              </option>
            ))}
            <option value="">비자 상관없이 답변</option>
          </select>
        </label>
      )}

      {hasMore && (
        <div className="load-more ai-load-more">
          <button type="button" className="btn btn-secondary btn-sm" disabled={loadingMore} onClick={loadMore}>
            {loadingMore ? '불러오는 중…' : '이전 대화 더 보기'}
          </button>
        </div>
      )}
      {historyError && (
        <p className="error" role="alert">
          {historyError}
        </p>
      )}

      {loadedPages === null ? (
        <p className="loading">불러오는 중…</p>
      ) : empty ? (
        <div className="chat-empty">
          <Mei mood="happy" size={96} sparkles />
          <p>
            <strong>비자 준비하다 궁금한 게 생겼나요?</strong>
            <small>공식 안내를 찾아보고 출처와 함께 알려 드릴게요.</small>
          </p>
        </div>
      ) : (
        <ol className="chat" aria-live="polite">
          {messages.map((m) => (
            <li key={m.key} className="chat-turn">
              <div className="chat-row me">
                <p className="chat-bubble me">
                  <PlainText text={m.question} />
                </p>
              </div>
              {(m.pending || m.answer !== null) && (
                <div className="chat-row from-mei">
                  <Mei mood={m.pending ? 'happy' : m.answerable ? 'happy' : 'worried'} size={36} className="chat-avatar" />
                  <div className={`chat-bubble from-mei ${!m.pending && !m.answerable ? 'unsure' : ''}`}>
                    {m.pending ? (
                      <p className="chat-typing">
                        메이가 확인하는 중…
                        <span className="dots" aria-hidden="true">
                          <i />
                          <i />
                          <i />
                        </span>
                      </p>
                    ) : (
                      <>
                        {!m.answerable && <p className="chat-unsure-label">확실하게 답하기 어려운 질문이에요</p>}
                        <p>
                          <PlainText text={m.answer ?? ''} />
                        </p>
                        <SourceChips sources={m.sources} />
                      </>
                    )}
                  </div>
                </div>
              )}
              {m.error && (
                <p className="error small chat-error" role="alert">
                  {m.error}
                </p>
              )}
            </li>
          ))}
        </ol>
      )}

      {blocked && <LimitNotice />}

      <div className="composer-wrap">
        {empty && !blocked && (
          <div className="chip-scroller ai-examples" role="group" aria-label="예시 질문">
            {EXAMPLES.map((q) => (
              <button key={q} type="button" className="filter-chip" onClick={() => pickExample(q)}>
                {q}
              </button>
            ))}
          </div>
        )}
        <form className="composer" onSubmit={send}>
          <label className="sr-only" htmlFor="ai-question">
            질문
          </label>
          <textarea
            id="ai-question"
            ref={inputRef}
            rows={1}
            value={input}
            placeholder={blocked ? '오늘은 질문을 다 썼어요' : '메이에게 물어보세요'}
            disabled={blocked}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={handleKeyDown}
          />
          <CharCounter value={input} max={AI_LIMITS.question} />
          <button
            type="submit"
            className="composer-send"
            aria-label="보내기"
            disabled={sending || blocked || !input.trim() || tooLong}
          >
            <SendIcon size={20} />
          </button>
        </form>
        <AiDisclaimer />
      </div>
    </section>
  );
}

function fromHistory(it: {
  id: number;
  question: string;
  answer: string;
  answerable: boolean;
  sources: AiSource[];
}): Message {
  return {
    key: it.id,
    question: it.question,
    answer: it.answer,
    answerable: it.answerable,
    sources: it.sources ?? [],
    pending: false,
    error: null,
  };
}
