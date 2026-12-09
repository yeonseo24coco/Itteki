import { useState } from 'react';
import { Link } from 'react-router';
import { fetchExchangeRate, fetchHomeNews, fetchPhraseOfTheDay, fetchPopularPosts } from '../../api/home';
import { setPhraseFavorite } from '../../api/phrases';
import { useJapaneseSpeech } from '../../hooks/useJapaneseSpeech';
import { CommentIcon, HeartIcon, SpeakerIcon, StarIcon } from '../Icons';
import { CardHead, MoreLink, SampleBadge, SectionError, Skeleton } from './SectionParts';
import { useSection } from './useSection';

/* ---------------------------------------------------------------- 오늘의 일본어 */

export function PhraseOfDayCard() {
  const { state, reload, update } = useSection(fetchPhraseOfTheDay);
  const speech = useJapaneseSpeech();
  const [busy, setBusy] = useState(false);

  let body;
  if (state.status === 'loading') body = <Skeleton lines={3} label="오늘의 일본어" />;
  else if (state.status === 'error') body = <SectionError what="오늘의 일본어" onRetry={reload} />;
  else {
    const p = state.data;
    const speaking = speech.speakingId === p.id;
    const toggleFavorite = async () => {
      if (busy) return;
      setBusy(true);
      const next = !p.favorite;
      update((prev) => ({ ...prev, favorite: next }));
      try {
        const value = await setPhraseFavorite(p.id, next);
        update((prev) => ({ ...prev, favorite: value }));
      } catch {
        update((prev) => ({ ...prev, favorite: !next }));
      } finally {
        setBusy(false);
      }
    };
    body = (
      <>
        <p className="hm-phrase-situation">
          <span className="hm-chip">{p.categoryLabel}</span>
          {p.situation}
        </p>
        <div className="hm-phrase-main">
          <div className="hm-phrase-text">
            <p className="hm-phrase-ja" lang="ja">
              {p.japanese}
            </p>
            <p className="hm-phrase-reading" lang="ja">
              {p.reading}
            </p>
          </div>
          <div className="hm-phrase-actions">
            {speech.supported && (
              <button
                type="button"
                className={`icon-btn speak ${speaking ? 'on' : ''}`}
                aria-label={speaking ? '듣기 멈추기' : '일본어로 듣기'}
                onClick={() => (speaking ? speech.stop() : speech.speak(p.id, p.japanese))}
              >
                <SpeakerIcon size={20} />
              </button>
            )}
            <button
              type="button"
              className={`icon-btn star ${p.favorite ? 'on' : ''}`}
              aria-pressed={p.favorite}
              aria-label={p.favorite ? '즐겨찾기 해제' : '즐겨찾기'}
              disabled={busy}
              onClick={toggleFavorite}
            >
              <StarIcon size={22} filled={p.favorite} />
            </button>
          </div>
        </div>
        <p className="hm-phrase-ko">{p.korean}</p>
      </>
    );
  }

  const category = state.status === 'ok' ? state.data.category : null;
  return (
    <section className="card hm-card hm-phrase" aria-labelledby="hm-phrase-title">
      <CardHead id="hm-phrase-title" eyebrow="하루 한 문장" title="오늘의 일본어" />
      {body}
      <MoreLink to={category ? `/phrases?category=${encodeURIComponent(category)}` : '/phrases'}>표현 더 보기</MoreLink>
    </section>
  );
}

/* ---------------------------------------------------------------- 환율 */

export function ExchangeRateCard() {
  const { state, reload } = useSection(fetchExchangeRate);

  let body;
  if (state.status === 'loading') body = <Skeleton lines={2} label="엔화 환율" />;
  else if (state.status === 'error') body = <SectionError what="환율" onRetry={reload} />;
  else {
    const r = state.data;
    const krw = r.krw.toLocaleString('ko-KR', { maximumFractionDigits: 2 });
    body = (
      <>
        <p className="hm-rate-value">
          <span className="hm-rate-unit">{r.unit.toLocaleString('ko-KR')}엔 =</span>
          <strong>{krw}</strong>
          <span className="hm-rate-unit">원</span>
        </p>
        <p className="hm-rate-meta">
          {r.baseDate} 기준 · {r.source}
        </p>
        {r.sample && <p className="hm-note">API 키를 설정하면 실제 환율이 표시돼요.</p>}
      </>
    );
  }

  return (
    <section className="card hm-card hm-rate" aria-labelledby="hm-rate-title">
      <CardHead
        id="hm-rate-title"
        eyebrow="환전 계획 세울 때"
        title="엔화 환율"
        aside={state.status === 'ok' && state.data.sample ? <SampleBadge /> : <span className="hm-yen" aria-hidden="true">¥</span>}
      />
      {body}
    </section>
  );
}

/* ---------------------------------------------------------------- 뉴스 */

const isWebLink = (url: string) => /^https?:\/\//i.test(url.trim());

/** 서버 문자열을 그대로 쓰되, ISO 날짜면 yyyy.MM.dd 로만 다듬는다 (날짜 계산 없음) */
function formatPublished(s: string) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(s);
  return m ? `${m[1]}.${m[2]}.${m[3]}` : s;
}

export function NewsCard() {
  const { state, reload } = useSection(fetchHomeNews);

  let body;
  if (state.status === 'loading') body = <Skeleton lines={6} label="한·일 뉴스" />;
  else if (state.status === 'error') body = <SectionError what="뉴스" onRetry={reload} />;
  else if (state.data.items.length === 0) body = <p className="hm-note">아직 새 소식이 없어요.</p>;
  else {
    body = (
      <ul className="hm-news-list">
        {state.data.items.slice(0, 6).map((n, i) => {
          const inner = (
            <>
              <span className="hm-news-title">{n.title}</span>
              <span className="hm-news-meta">
                {n.source}
                {n.publishedAt && <> · {formatPublished(n.publishedAt)}</>}
              </span>
            </>
          );
          return (
            <li key={`${i}-${n.link}`}>
              {isWebLink(n.link) ? (
                <a href={n.link} target="_blank" rel="noopener noreferrer" className="hm-news">
                  {inner}
                  <span className="sr-only">(새 탭에서 열림)</span>
                </a>
              ) : (
                <div className="hm-news">{inner}</div>
              )}
            </li>
          );
        })}
      </ul>
    );
  }

  return (
    <section className="card hm-card hm-news-card" aria-labelledby="hm-news-title">
      <CardHead
        id="hm-news-title"
        eyebrow="출국 전 알아두면 좋은"
        title="한·일 뉴스"
        aside={state.status === 'ok' && state.data.sample ? <SampleBadge>샘플 뉴스</SampleBadge> : undefined}
      />
      {body}
      <p className="hm-credit">뉴스 제공: 네이버</p>
    </section>
  );
}

/* ---------------------------------------------------------------- 커뮤니티 인기글 */

export function PopularPostsCard() {
  const { state, reload } = useSection(fetchPopularPosts);

  let body;
  if (state.status === 'loading') body = <Skeleton lines={3} label="커뮤니티 인기글" />;
  else if (state.status === 'error') body = <SectionError what="인기글" onRetry={reload} />;
  else if (state.data.length === 0) body = <p className="hm-note">아직 인기글이 없어요. 첫 글을 남겨 보세요!</p>;
  else {
    body = (
      <ol className="hm-post-list">
        {state.data.slice(0, 3).map((p, i) => (
          <li key={p.id}>
            <Link to={`/community/${p.id}`} className="hm-post">
              <span className="hm-post-rank" aria-hidden="true">
                {i + 1}
              </span>
              <span className="hm-post-body">
                <span className="hm-chip">{p.categoryLabel}</span>
                <strong>{p.title}</strong>
                <span className="hm-post-meta">
                  <span>
                    <HeartIcon size={14} />
                    <span className="sr-only">좋아요</span> {p.likeCount}
                  </span>
                  <span>
                    <CommentIcon size={14} />
                    <span className="sr-only">댓글</span> {p.commentCount}
                  </span>
                </span>
              </span>
            </Link>
          </li>
        ))}
      </ol>
    );
  }

  return (
    <section className="card hm-card hm-popular" aria-labelledby="hm-popular-title">
      <CardHead id="hm-popular-title" eyebrow="선배들은 지금" title="커뮤니티 인기글" />
      {body}
      <MoreLink to="/community">커뮤니티 가기</MoreLink>
    </section>
  );
}
