import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router';
import {
  errorMessage,
  fetchPostCategories,
  fetchPosts,
  formatRelative,
  type CodeLabel,
  type PostSummary,
} from '../../api/community';
import { CommentIcon, HeartIcon, PenIcon, SearchIcon } from '../../components/Icons';
import Mei from '../../components/Mei';

const PAGE_SIZE = 20;
const DEBOUNCE_MS = 400;

function PostCard({ post }: { post: PostSummary }) {
  return (
    <li>
      <Link to={`/community/${post.id}`} className="post-card">
        <span className="post-card-head">
          <span className="badge">{post.categoryLabel}</span>
          {post.mine && <span className="tag">내 글</span>}
        </span>
        <strong className="post-card-title">{post.title}</strong>
        {post.excerpt && <span className="post-card-excerpt">{post.excerpt}</span>}
        <span className="post-meta">
          <span className="post-author">{post.authorNickname}</span>
          <span className="post-stat" aria-label={`좋아요 ${post.likeCount}개`}>
            <HeartIcon size={15} />
            {post.likeCount}
          </span>
          <span className="post-stat" aria-label={`댓글 ${post.commentCount}개`}>
            <CommentIcon size={15} />
            {post.commentCount}
          </span>
          <time className="post-date" dateTime={post.createdAt}>
            {formatRelative(post.createdAt)}
          </time>
        </span>
      </Link>
    </li>
  );
}

export default function CommunityListPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const category = searchParams.get('category') ?? '';
  const q = searchParams.get('q') ?? '';

  const [categories, setCategories] = useState<CodeLabel[]>([]);
  const [query, setQuery] = useState(q);
  const [items, setItems] = useState<PostSummary[] | null>(null);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  /** 늦게 도착한 이전 검색 결과가 덮어쓰지 않도록 */
  const requestSeq = useRef(0);

  useEffect(() => {
    fetchPostCategories()
      .then(setCategories)
      .catch(() => undefined); // 칩이 없어도 전체 목록은 볼 수 있다
  }, []);

  // URL(카테고리·검색어)이 바뀌면 첫 페이지부터 다시
  useEffect(() => {
    const seq = ++requestSeq.current;
    setItems(null);
    setError(null);
    fetchPosts({ category, q, page: 0, size: PAGE_SIZE })
      .then((res) => {
        if (seq !== requestSeq.current) return;
        setItems(res.items);
        setHasNext(res.hasNext);
        setPage(0);
      })
      .catch((err) => {
        if (seq !== requestSeq.current) return;
        setItems([]);
        setHasNext(false);
        setError(errorMessage(err, '글을 불러오지 못했어요.'));
      });
  }, [category, q]);

  function updateParams(next: { category?: string; q?: string }) {
    const sp = new URLSearchParams(searchParams);
    for (const [k, v] of Object.entries(next)) {
      if (v) sp.set(k, v);
      else sp.delete(k);
    }
    setSearchParams(sp, { replace: true });
  }

  // 입력을 멈추면 검색 (디바운스)
  useEffect(() => {
    const trimmed = query.trim();
    if (trimmed === q) return;
    const t = window.setTimeout(() => updateParams({ q: trimmed }), DEBOUNCE_MS);
    return () => window.clearTimeout(t);
  }, [query]);

  function handleSearch(e: FormEvent) {
    e.preventDefault();
    updateParams({ q: query.trim() });
  }

  async function handleLoadMore() {
    const next = page + 1;
    const seq = requestSeq.current;
    setLoadingMore(true);
    setError(null);
    try {
      const res = await fetchPosts({ category, q, page: next, size: PAGE_SIZE });
      if (seq !== requestSeq.current) return;
      // 그사이 새 글이 올라오면 페이지 경계가 밀려 중복될 수 있어 id로 걸러 낸다
      setItems((prev) => {
        const seen = new Set(prev?.map((p) => p.id));
        return [...(prev ?? []), ...res.items.filter((p) => !seen.has(p.id))];
      });
      setPage(next);
      setHasNext(res.hasNext);
    } catch (err) {
      setError(errorMessage(err, '글을 더 불러오지 못했어요.'));
    } finally {
      setLoadingMore(false);
    }
  }

  const filtered = Boolean(category || q);

  return (
    <section className="community-page">
      <div className="page-head community-head">
        <div>
          <p className="eyebrow">커뮤니티</p>
          <h1 className="headline">
            먼저 다녀온 <em>선배들</em>과
            <br />
            이야기해요
          </h1>
        </div>
        <Link to="/community/new" className="btn btn-sm desktop-only">
          <PenIcon size={18} />
          <span>글쓰기</span>
        </Link>
      </div>

      <form className="search-box" role="search" onSubmit={handleSearch}>
        <SearchIcon size={20} />
        <label htmlFor="community-q" className="sr-only">
          글 검색
        </label>
        <input
          id="community-q"
          type="search"
          value={query}
          placeholder="궁금한 내용을 검색해 보세요"
          enterKeyHint="search"
          onChange={(e) => setQuery(e.target.value)}
        />
      </form>

      <div className="chip-scroller" role="group" aria-label="카테고리">
        <button
          type="button"
          className={`filter-chip ${category === '' ? 'on' : ''}`}
          aria-pressed={category === ''}
          onClick={() => updateParams({ category: '' })}
        >
          전체
        </button>
        {categories.map((c) => (
          <button
            key={c.code}
            type="button"
            className={`filter-chip ${category === c.code ? 'on' : ''}`}
            aria-pressed={category === c.code}
            onClick={() => updateParams({ category: c.code })}
          >
            {c.label}
          </button>
        ))}
      </div>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      {items === null ? (
        <p className="loading">불러오는 중…</p>
      ) : items.length === 0 ? (
        !error && (
          <div className="card empty-state">
            <Mei mood="sleepy" size={120} />
            <h2 className="card-title">{filtered ? '찾는 글이 없어요' : '아직 글이 없어요'}</h2>
            <p className="card-sub">
              {filtered ? '다른 검색어나 카테고리로 찾아보세요.' : '첫 번째 이야기를 남겨 주세요. 메이가 기다리고 있어요.'}
            </p>
            <Link to="/community/new" className="btn">
              <PenIcon size={18} />
              <span>글쓰기</span>
            </Link>
          </div>
        )
      ) : (
        <ul className="post-list">
          {items.map((p) => (
            <PostCard key={p.id} post={p} />
          ))}
        </ul>
      )}

      {hasNext && (
        <div className="load-more">
          <button type="button" className="btn btn-secondary" disabled={loadingMore} onClick={handleLoadMore}>
            {loadingMore ? '불러오는 중…' : '더 보기'}
          </button>
        </div>
      )}

      <Link to="/community/new" className="fab" aria-label="글쓰기">
        <PenIcon size={24} />
      </Link>
    </section>
  );
}
