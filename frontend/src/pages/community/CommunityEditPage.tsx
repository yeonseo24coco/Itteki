import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { ApiError } from '../../api/client';
import {
  COMMUNITY_LIMITS,
  createPost,
  errorMessage,
  fetchPost,
  fetchPostCategories,
  updatePost,
  type CodeLabel,
  type PostInput,
} from '../../api/community';
import { CharCounter } from '../../components/AiParts';
import { useLeaveGuard } from '../../components/CommunityParts';
import { ChevronRight } from '../../components/Icons';
import Mei from '../../components/Mei';

const EMPTY: PostInput = { category: '', title: '', content: '' };

export default function CommunityEditPage() {
  const { id: idParam } = useParams();
  const navigate = useNavigate();
  const isNew = idParam === undefined;
  const postId = isNew ? null : Number(idParam);

  const [categories, setCategories] = useState<CodeLabel[] | null>(null);
  /** 불러온 원본 (변경 여부 비교용). 새 글은 EMPTY */
  const [original, setOriginal] = useState<PostInput | null>(isNew ? EMPTY : null);
  const [form, setForm] = useState<PostInput>(EMPTY);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);

  useEffect(() => {
    fetchPostCategories()
      .then(setCategories)
      .catch(() => setCategories([]));
  }, []);

  useEffect(() => {
    if (isNew) return;
    if (!postId || !Number.isInteger(postId)) {
      setLoadError('글을 찾을 수 없어요.');
      return;
    }
    let cancelled = false;
    fetchPost(postId)
      .then((p) => {
        if (cancelled) return;
        if (!p.mine) {
          setLoadError('내가 쓴 글만 수정할 수 있어요.');
          return;
        }
        if (p.status === 'DELETED') {
          setLoadError('삭제된 글이에요.');
          return;
        }
        const loaded = { category: p.category, title: p.title, content: p.content };
        setOriginal(loaded);
        setForm(loaded);
      })
      .catch((err) => {
        if (cancelled) return;
        setLoadError(
          err instanceof ApiError && err.status === 404 ? '글을 찾을 수 없어요.' : errorMessage(err, '글을 불러오지 못했어요.'),
        );
      });
    return () => {
      cancelled = true;
    };
  }, [isNew, postId]);

  const dirty =
    original !== null &&
    !done &&
    (form.category !== original.category || form.title !== original.title || form.content !== original.content);
  useLeaveGuard(dirty);

  const titleTooLong = form.title.length > COMMUNITY_LIMITS.title;
  const contentTooLong = form.content.length > COMMUNITY_LIMITS.content;
  const invalid = !form.category || !form.title.trim() || !form.content.trim() || titleTooLong || contentTooLong;

  function change(patch: Partial<PostInput>) {
    setForm((f) => ({ ...f, ...patch }));
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (invalid) return;
    setSubmitting(true);
    setError(null);
    const input = { category: form.category, title: form.title.trim(), content: form.content };
    try {
      const saved = postId ? await updatePost(postId, input) : await createPost(input);
      setDone(true); // 이탈 경고 해제
      navigate(`/community/${saved.id}`, { replace: true });
    } catch (err) {
      setError(errorMessage(err, '저장하지 못했어요. 잠시 후 다시 시도해 주세요.'));
      setSubmitting(false);
    }
  }

  const backTo = postId ? `/community/${postId}` : '/community';

  if (loadError) {
    return (
      <section className="community-page">
        <div className="card empty-state">
          <Mei mood="worried" size={110} />
          <h1 className="card-title">{loadError}</h1>
          <Link to="/community" className="btn">
            <span>커뮤니티로</span>
            <ChevronRight />
          </Link>
        </div>
      </section>
    );
  }

  if (original === null) return <p className="loading">불러오는 중…</p>;

  return (
    <section className="community-page">
      <Link to={backTo} className="ai-back">
        <span className="ai-back-chev" aria-hidden="true">
          <ChevronRight size={16} />
        </span>
        {postId ? '글로 돌아가기' : '커뮤니티'}
      </Link>

      <div className="page-head">
        <div>
          <p className="eyebrow">커뮤니티</p>
          <h1 className="headline sm">{isNew ? '이야기 남기기' : '글 수정하기'}</h1>
        </div>
        <Mei mood="happy" size={64} className="page-head-mei" />
      </div>

      <form className="card form post-form" onSubmit={handleSubmit}>
        <label>
          카테고리
          <select
            value={form.category}
            required
            disabled={!categories}
            onChange={(e) => change({ category: e.target.value })}
          >
            <option value="" disabled>
              {categories ? '카테고리를 골라 주세요' : '불러오는 중…'}
            </option>
            {categories?.map((c) => (
              <option key={c.code} value={c.code}>
                {c.label}
              </option>
            ))}
          </select>
        </label>

        <div className="post-field">
          <label className="writing-label" htmlFor="post-title">
            <span>제목</span>
            <CharCounter value={form.title} max={COMMUNITY_LIMITS.title} />
          </label>
          <input
            id="post-title"
            type="text"
            value={form.title}
            required
            placeholder="제목을 입력해 주세요"
            onChange={(e) => change({ title: e.target.value })}
          />
        </div>

        <div className="post-field">
          <label className="writing-label" htmlFor="post-content">
            <span>본문</span>
            <CharCounter value={form.content} max={COMMUNITY_LIMITS.content} />
          </label>
          <textarea
            id="post-content"
            className="writing-textarea"
            value={form.content}
            required
            placeholder="경험이나 궁금한 점을 자유롭게 적어 주세요. 개인정보(연락처·여권번호 등)는 쓰지 말아 주세요."
            onChange={(e) => change({ content: e.target.value })}
          />
        </div>

        {(titleTooLong || contentTooLong) && (
          <p className="error small" role="alert">
            {titleTooLong ? `제목은 ${COMMUNITY_LIMITS.title}자까지` : `본문은 ${COMMUNITY_LIMITS.content.toLocaleString()}자까지`} 쓸 수
            있어요.
          </p>
        )}
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}

        <div className="writing-actions">
          <Link to={backTo} className="btn btn-secondary btn-sm">
            취소
          </Link>
          <button type="submit" className="btn btn-sm" disabled={invalid || submitting || (!isNew && !dirty)}>
            {submitting ? '저장하는 중…' : isNew ? '등록하기' : '수정 완료'}
          </button>
        </div>
      </form>
    </section>
  );
}
