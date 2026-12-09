import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { ApiError } from '../api/client';
import {
  fetchPhraseCategories,
  fetchPhrases,
  setPhraseFavorite,
  type Phrase,
  type PhraseCategory,
  type PhraseFilter,
} from '../api/phrases';
import { ChevronRight, SpeakerIcon, StarIcon } from '../components/Icons';
import Mei from '../components/Mei';
import { useJapaneseSpeech } from '../hooks/useJapaneseSpeech';

const READING_KEY = 'visamate.phrases.showReading';

function loadShowReading() {
  try {
    return localStorage.getItem(READING_KEY) !== 'false';
  } catch {
    return true;
  }
}

function saveShowReading(value: boolean) {
  try {
    localStorage.setItem(READING_KEY, String(value));
  } catch {
    /* 저장 못 해도 이번 화면에서는 그대로 동작 */
  }
}

/** ?template=1,2 → [1, 2] (숫자 아닌 값은 버림) */
function parseIds(raw: string | null): number[] {
  if (!raw) return [];
  return raw
    .split(',')
    .map((s) => Number(s.trim()))
    .filter((n) => Number.isInteger(n) && n > 0);
}

/** 쿼리스트링 → 조회 조건. 우선순위: template > favorite > category > 전체 */
function filterFromParams(params: URLSearchParams): PhraseFilter {
  const ids = parseIds(params.get('template'));
  if (ids.length > 0) return { kind: 'templates', taskTemplateIds: ids };
  if (params.get('favorite') === 'true') return { kind: 'favorite' };
  const category = params.get('category');
  if (category) return { kind: 'category', category };
  return { kind: 'all' };
}

function filterKey(f: PhraseFilter) {
  switch (f.kind) {
    case 'category':
      return `c:${f.category}`;
    case 'templates':
      return `t:${f.taskTemplateIds.join(',')}`;
    default:
      return f.kind;
  }
}

export default function PhrasesPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const filter = useMemo(() => filterFromParams(searchParams), [searchParams]);
  const key = filterKey(filter);

  const [categories, setCategories] = useState<PhraseCategory[] | null>(null);
  /** 마지막으로 불러온 조건과 결과. key가 다르면 아직 불러오는 중 */
  const [result, setResult] = useState<{ key: string; phrases: Phrase[] } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [pendingIds, setPendingIds] = useState<Set<number>>(() => new Set());
  const [showReading, setShowReading] = useState(loadShowReading);
  const speech = useJapaneseSpeech();

  useEffect(() => {
    fetchPhraseCategories()
      .then(setCategories)
      .catch(() => setCategories([])); // 칩이 없어도 표현 목록은 볼 수 있다
  }, []);

  useEffect(() => {
    let cancelled = false;
    setError(null);
    fetchPhrases(filter)
      .then((phrases) => !cancelled && setResult({ key, phrases }))
      .catch((err) => {
        if (cancelled) return;
        setError(err instanceof ApiError ? err.message : '표현을 불러오지 못했습니다.');
        setResult({ key, phrases: [] });
      });
    return () => {
      cancelled = true;
    };
    // filter는 key가 같으면 같은 조건이라 key만 의존한다
  }, [key]);

  const phrases = result?.key === key ? result.phrases : null;

  const toggleFavorite = useCallback(async (phrase: Phrase) => {
    const next = !phrase.favorite;
    const apply = (value: boolean) =>
      setResult((prev) =>
        prev && { ...prev, phrases: prev.phrases.map((p) => (p.id === phrase.id ? { ...p, favorite: value } : p)) },
      );
    apply(next); // 낙관적 업데이트
    setPendingIds((s) => new Set(s).add(phrase.id));
    try {
      const saved = await setPhraseFavorite(phrase.id, next);
      apply(saved);
    } catch (err) {
      apply(!next); // 실패 → 되돌림
      setError(err instanceof ApiError ? err.message : '즐겨찾기를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      setPendingIds((s) => {
        const copy = new Set(s);
        copy.delete(phrase.id);
        return copy;
      });
    }
  }, []);

  function select(params: Record<string, string>) {
    speech.stop();
    setSearchParams(params);
  }

  function handleReadingToggle() {
    setShowReading((v) => {
      saveShowReading(!v);
      return !v;
    });
  }

  const total = categories?.reduce((sum, c) => sum + c.count, 0);
  const activeCategory = filter.kind === 'category' ? filter.category : null;
  const activeLabel =
    filter.kind === 'favorite'
      ? '즐겨찾기'
      : filter.kind === 'templates'
        ? '이 할 일에 쓰는 표현'
        : filter.kind === 'category'
          ? (categories?.find((c) => c.code === filter.category)?.label ?? phrases?.[0]?.categoryLabel ?? '표현')
          : '전체 표현';

  return (
    <section className="phrases-page">
      <div className="page-head phrases-head">
        <div>
          <p className="eyebrow">상황별 일본어 표현</p>
          <h1 className="headline sm">
            상황별 <em>일본어</em>,
            <br />
            메이가 알려 줄게요
          </h1>
        </div>
        <Mei mood="happy" size={84} sparkles className="page-head-mei" />
      </div>

      <div className="chip-scroller" role="group" aria-label="표현 카테고리">
        <button
          type="button"
          className={`filter-chip ${filter.kind === 'all' ? 'on' : ''}`}
          aria-pressed={filter.kind === 'all'}
          onClick={() => select({})}
        >
          전체{total !== undefined && <span className="filter-count">{total}</span>}
        </button>
        <button
          type="button"
          className={`filter-chip ${filter.kind === 'favorite' ? 'on' : ''}`}
          aria-pressed={filter.kind === 'favorite'}
          onClick={() => select({ favorite: 'true' })}
        >
          <StarIcon size={15} filled={filter.kind === 'favorite'} />
          즐겨찾기
        </button>
        {categories?.map((c) => (
          <button
            key={c.code}
            type="button"
            className={`filter-chip ${activeCategory === c.code ? 'on' : ''}`}
            aria-pressed={activeCategory === c.code}
            onClick={() => select({ category: c.code })}
          >
            {c.label}
            <span className="filter-count">{c.count}</span>
          </button>
        ))}
      </div>

      {filter.kind === 'templates' && (
        <div className="phrases-context">
          <span>
            <strong>이 할 일에 쓰는 표현</strong>
            <small>타임라인에서 고른 할 일과 관련된 표현만 모았어요</small>
          </span>
          <button type="button" className="text-btn" onClick={() => select({})}>
            전체 보기
          </button>
        </div>
      )}

      <div className="phrases-toolbar">
        <h2 className="section-title">
          {activeLabel}
          {phrases && <span className="muted phrases-total"> {phrases.length}개</span>}
        </h2>
        <label className="switch">
          <input type="checkbox" checked={showReading} onChange={handleReadingToggle} />
          <span className="switch-track" aria-hidden="true" />
          <span>읽는 법</span>
        </label>
      </div>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      {phrases === null ? (
        <p className="loading">불러오는 중…</p>
      ) : phrases.length === 0 ? (
        filter.kind === 'favorite' ? (
          <div className="card empty-state">
            <Mei mood="sleepy" size={120} />
            <h2 className="card-title">아직 즐겨찾기한 표현이 없어요</h2>
            <p className="card-sub">자주 쓸 것 같은 표현에 ☆를 눌러 두면 여기에서 바로 꺼내 볼 수 있어요.</p>
            <button type="button" className="btn" onClick={() => select({})}>
              <span>전체 표현 보기</span>
              <ChevronRight />
            </button>
          </div>
        ) : (
          !error && (
            <div className="card empty-state">
              <Mei mood="sleepy" size={120} />
              <h2 className="card-title">아직 준비된 표현이 없어요</h2>
              <p className="card-sub">메이가 열심히 모으는 중이에요. 다른 카테고리를 둘러봐 주세요.</p>
            </div>
          )
        )
      ) : (
        <ul className="phrase-list">
          {phrases.map((p) => (
            <li key={p.id} className="phrase-card">
              <div className="phrase-body">
                <p className="phrase-situation">
                  {filter.kind !== 'category' && <span className="phrase-cat">{p.categoryLabel}</span>}
                  {p.situation}
                </p>
                <p className="phrase-ja" lang="ja">
                  {p.japanese}
                </p>
                {showReading && p.reading && (
                  <p className="phrase-reading" lang="ja">
                    {p.reading}
                  </p>
                )}
                <p className="phrase-ko">{p.korean}</p>
              </div>
              <div className="phrase-actions">
                <button
                  type="button"
                  className={`icon-btn star ${p.favorite ? 'on' : ''}`}
                  aria-pressed={p.favorite}
                  aria-label={p.favorite ? '즐겨찾기 해제' : '즐겨찾기'}
                  disabled={pendingIds.has(p.id)}
                  onClick={() => toggleFavorite(p)}
                >
                  <StarIcon size={22} filled={p.favorite} />
                </button>
                {speech.supported && (
                  <button
                    type="button"
                    className={`icon-btn speak ${speech.speakingId === p.id ? 'on' : ''}`}
                    aria-label={speech.speakingId === p.id ? '듣기 멈추기' : '일본어로 듣기'}
                    onClick={() => (speech.speakingId === p.id ? speech.stop() : speech.speak(p.id, p.japanese))}
                  >
                    <SpeakerIcon size={22} />
                  </button>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}

      {filter.kind === 'category' && phrases && phrases.length > 0 && (
        <p className="phrases-foot">
          <Link to="/phrases">전체 표현 보기</Link>
        </p>
      )}
    </section>
  );
}
