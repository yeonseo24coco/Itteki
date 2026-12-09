import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { ApiError } from '../../api/client';
import {
  COMMUNITY_LIMITS,
  createComment,
  deleteComment,
  deletePost,
  errorMessage,
  fetchComments,
  fetchPost,
  formatDateTime,
  formatRelative,
  likePost,
  unlikePost,
  updateComment,
  type Comment,
  type PostDetail,
  type ReportTargetType,
} from '../../api/community';
import { CharCounter } from '../../components/AiParts';
import { ReportDialog } from '../../components/CommunityParts';
import { ChevronRight, CommentIcon, EyeIcon, FlagIcon, HeartIcon, ReplyIcon } from '../../components/Icons';
import Mei from '../../components/Mei';

function BackLink() {
  return (
    <Link to="/community" className="ai-back">
      <span className="ai-back-chev" aria-hidden="true">
        <ChevronRight size={16} />
      </span>
      커뮤니티
    </Link>
  );
}

/** 댓글 입력창 — 새 댓글·답글·수정에 함께 쓴다 */
function CommentForm({
  initial = '',
  placeholder,
  submitLabel,
  autoFocus,
  onSubmit,
  onCancel,
}: {
  initial?: string;
  placeholder: string;
  submitLabel: string;
  autoFocus?: boolean;
  onSubmit: (content: string) => Promise<boolean>;
  onCancel?: () => void;
}) {
  const [content, setContent] = useState(initial);
  const [submitting, setSubmitting] = useState(false);
  const blank = content.trim().length === 0;
  const tooLong = content.length > COMMUNITY_LIMITS.comment;

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (blank || tooLong) return;
    setSubmitting(true);
    const ok = await onSubmit(content.trim());
    setSubmitting(false);
    if (ok && !initial) setContent('');
  }

  return (
    <form className="comment-form" onSubmit={submit}>
      <textarea
        className="ai-textarea comment-textarea"
        value={content}
        rows={2}
        placeholder={placeholder}
        aria-label={placeholder}
        autoFocus={autoFocus}
        onChange={(e) => setContent(e.target.value)}
      />
      <div className="comment-form-actions">
        <CharCounter value={content} max={COMMUNITY_LIMITS.comment} />
        {onCancel && (
          <button type="button" className="text-btn" onClick={onCancel}>
            취소
          </button>
        )}
        <button type="submit" className="btn btn-sm" disabled={blank || tooLong || submitting || content === initial}>
          {submitting ? '보내는 중…' : submitLabel}
        </button>
      </div>
    </form>
  );
}

interface CommentItemProps {
  comment: Comment;
  isReply?: boolean;
  replyingTo: number | null;
  editing: number | null;
  setReplyingTo: (id: number | null) => void;
  setEditing: (id: number | null) => void;
  onReply: (parentId: number, content: string) => Promise<boolean>;
  onEdit: (id: number, content: string) => Promise<boolean>;
  onDelete: (id: number) => void;
  onReport: (id: number) => void;
}

function CommentItem(props: CommentItemProps) {
  const { comment: c, isReply, replyingTo, editing, setReplyingTo, setEditing, onReply, onEdit, onDelete, onReport } = props;
  const gone = c.deleted || c.hidden || c.content === null;

  return (
    <li className={`comment ${isReply ? 'reply' : ''}`}>
      {isReply && (
        <span className="comment-reply-mark" aria-hidden="true">
          <ReplyIcon size={16} />
        </span>
      )}
      <div className="comment-main">
        {gone ? (
          <p className="comment-gone">{c.hidden && !c.deleted ? '숨겨진 댓글이에요' : '삭제된 댓글이에요'}</p>
        ) : (
          <>
            <div className="comment-head">
              <strong className="comment-author">{c.authorNickname}</strong>
              {c.mine && <span className="tag">나</span>}
              <time className="comment-date" dateTime={c.createdAt} title={formatDateTime(c.createdAt)}>
                {formatRelative(c.createdAt)}
              </time>
            </div>
            {editing === c.id ? (
              <CommentForm
                initial={c.content ?? ''}
                placeholder="댓글 수정"
                submitLabel="수정"
                autoFocus
                onSubmit={(content) => onEdit(c.id, content)}
                onCancel={() => setEditing(null)}
              />
            ) : (
              <p className="comment-body">{c.content}</p>
            )}
            {editing !== c.id && (
              <div className="comment-actions">
                {!isReply && (
                  <button
                    type="button"
                    className="comment-action"
                    aria-expanded={replyingTo === c.id}
                    onClick={() => setReplyingTo(replyingTo === c.id ? null : c.id)}
                  >
                    답글
                  </button>
                )}
                {c.mine ? (
                  <>
                    <button type="button" className="comment-action" onClick={() => setEditing(c.id)}>
                      수정
                    </button>
                    <button type="button" className="comment-action" onClick={() => onDelete(c.id)}>
                      삭제
                    </button>
                  </>
                ) : (
                  <button type="button" className="comment-action" onClick={() => onReport(c.id)}>
                    신고
                  </button>
                )}
              </div>
            )}
          </>
        )}

        {!isReply && replyingTo === c.id && !gone && (
          <CommentForm
            placeholder={`${c.authorNickname}님에게 답글 쓰기`}
            submitLabel="답글 등록"
            autoFocus
            onSubmit={(content) => onReply(c.id, content)}
            onCancel={() => setReplyingTo(null)}
          />
        )}

        {c.replies.length > 0 && (
          <ul className="comment-replies">
            {c.replies.map((r) => (
              <CommentItem key={r.id} {...props} comment={r} isReply />
            ))}
          </ul>
        )}
      </div>
    </li>
  );
}

export default function CommunityPostPage() {
  const { id: idParam } = useParams();
  const postId = Number(idParam);
  const navigate = useNavigate();

  const [post, setPost] = useState<PostDetail | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [comments, setComments] = useState<Comment[] | null>(null);
  const [commentError, setCommentError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [liking, setLiking] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [replyingTo, setReplyingTo] = useState<number | null>(null);
  const [editing, setEditing] = useState<number | null>(null);
  const [report, setReport] = useState<{ type: ReportTargetType; id: number } | null>(null);

  useEffect(() => {
    if (!Number.isInteger(postId) || postId <= 0) {
      setLoadError('글을 찾을 수 없어요.');
      return;
    }
    let cancelled = false;
    setPost(null);
    setLoadError(null);
    fetchPost(postId)
      .then((p) => {
        if (cancelled) return;
        if (p.status === 'DELETED') setLoadError('삭제된 글이에요.');
        else setPost(p);
      })
      .catch((err) => {
        if (cancelled) return;
        setLoadError(
          err instanceof ApiError && (err.status === 404 || err.code === 'POST_NOT_FOUND')
            ? '글을 찾을 수 없어요.'
            : errorMessage(err, '글을 불러오지 못했어요.'),
        );
      });
    return () => {
      cancelled = true;
    };
  }, [postId]);

  const loadComments = useCallback(async () => {
    try {
      setComments(await fetchComments(postId));
      setCommentError(null);
    } catch (err) {
      setCommentError(errorMessage(err, '댓글을 불러오지 못했어요.'));
      setComments((prev) => prev ?? []);
    }
  }, [postId]);

  // 글이 로드되면 댓글을 부른다 (좋아요 등으로 post 객체가 바뀔 때는 다시 부르지 않는다)
  const loadedPostId = post?.id;
  useEffect(() => {
    if (loadedPostId) void loadComments();
  }, [loadedPostId, loadComments]);

  async function toggleLike() {
    if (!post || liking) return;
    const prev = { liked: post.liked, likeCount: post.likeCount };
    const nextLiked = !prev.liked;
    // 낙관적 반영 후 서버 값으로 맞춘다
    setPost({ ...post, liked: nextLiked, likeCount: Math.max(0, prev.likeCount + (nextLiked ? 1 : -1)) });
    setLiking(true);
    try {
      const res = nextLiked ? await likePost(post.id) : await unlikePost(post.id);
      setPost((p) => (p ? { ...p, ...res } : p));
    } catch (err) {
      setPost((p) => (p ? { ...p, ...prev } : p));
      setError(errorMessage(err, '좋아요를 반영하지 못했어요.'));
    } finally {
      setLiking(false);
    }
  }

  async function handleDeletePost() {
    if (!post || !window.confirm('이 글을 삭제할까요? 삭제한 글은 되돌릴 수 없어요.')) return;
    setDeleting(true);
    setError(null);
    try {
      await deletePost(post.id);
      navigate('/community', { replace: true });
    } catch (err) {
      setError(errorMessage(err, '글을 삭제하지 못했어요.'));
      setDeleting(false);
    }
  }

  async function handleCreateComment(content: string, parentId?: number) {
    setCommentError(null);
    try {
      await createComment(postId, content, parentId);
      setPost((p) => (p ? { ...p, commentCount: p.commentCount + 1 } : p));
      setReplyingTo(null);
      await loadComments();
      return true;
    } catch (err) {
      setCommentError(errorMessage(err, '댓글을 등록하지 못했어요.'));
      return false;
    }
  }

  async function handleEditComment(id: number, content: string) {
    setCommentError(null);
    try {
      await updateComment(id, content);
      setEditing(null);
      await loadComments();
      return true;
    } catch (err) {
      setCommentError(errorMessage(err, '댓글을 수정하지 못했어요.'));
      return false;
    }
  }

  async function handleDeleteComment(id: number) {
    if (!window.confirm('이 댓글을 삭제할까요?')) return;
    setCommentError(null);
    try {
      await deleteComment(id);
      setPost((p) => (p ? { ...p, commentCount: Math.max(0, p.commentCount - 1) } : p));
      await loadComments();
    } catch (err) {
      setCommentError(errorMessage(err, '댓글을 삭제하지 못했어요.'));
    }
  }

  if (loadError) {
    return (
      <section className="community-page">
        <BackLink />
        <div className="card empty-state">
          <Mei mood="worried" size={110} />
          <h1 className="card-title">{loadError}</h1>
          <p className="card-sub">삭제되었거나 볼 수 없는 글이에요.</p>
          <Link to="/community" className="btn">
            <span>커뮤니티로</span>
            <ChevronRight />
          </Link>
        </div>
      </section>
    );
  }

  if (!post) {
    return (
      <section className="community-page">
        <BackLink />
        <p className="loading">불러오는 중…</p>
      </section>
    );
  }

  return (
    <section className="community-page">
      <BackLink />

      {post.status === 'HIDDEN' && (
        <div className="hidden-banner" role="status">
          <FlagIcon size={20} />
          <p>
            <strong>신고가 접수되어 다른 사람에게 숨겨졌어요</strong>
            <small>관리자가 확인한 뒤 문제가 없으면 다시 보여요.</small>
          </p>
        </div>
      )}

      <article className="card post-detail">
        <header className="post-detail-head">
          <span className="badge">{post.categoryLabel}</span>
          <h1 className="post-detail-title">{post.title}</h1>
          <p className="post-meta">
            <span className="post-author">{post.authorNickname}</span>
            <time dateTime={post.createdAt}>{formatDateTime(post.createdAt)}</time>
            {post.edited && <span className="muted">(수정됨)</span>}
            <span className="post-stat" aria-label={`조회 ${post.viewCount}회`}>
              <EyeIcon size={15} />
              {post.viewCount}
            </span>
          </p>
        </header>

        {/* 사용자가 쓴 글은 텍스트로만 보여 준다 (HTML 해석 없음, 줄바꿈은 CSS로 유지) */}
        <div className="post-body">{post.content}</div>

        <footer className="post-detail-foot">
          <button
            type="button"
            className={`like-btn ${post.liked ? 'on' : ''}`}
            aria-pressed={post.liked}
            onClick={toggleLike}
          >
            <HeartIcon size={20} filled={post.liked} />
            <span>좋아요</span>
            <strong>{post.likeCount}</strong>
          </button>
          <span className="post-stat">
            <CommentIcon size={16} />
            댓글 {post.commentCount}
          </span>
          <span className="post-detail-tools">
            {post.mine ? (
              <>
                <Link to={`/community/${post.id}/edit`} className="text-btn">
                  수정
                </Link>
                <button type="button" className="text-btn danger" disabled={deleting} onClick={handleDeletePost}>
                  {deleting ? '삭제하는 중…' : '삭제'}
                </button>
              </>
            ) : (
              <button type="button" className="text-btn" onClick={() => setReport({ type: 'POST', id: post.id })}>
                <FlagIcon size={16} />
                신고
              </button>
            )}
          </span>
        </footer>
      </article>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      <section className="card comments" aria-labelledby="comments-title">
        <h2 id="comments-title" className="section-title">
          댓글 <span className="comments-count">{post.commentCount}</span>
        </h2>

        <CommentForm placeholder="따뜻한 댓글을 남겨 주세요" submitLabel="등록" onSubmit={(c) => handleCreateComment(c)} />

        {commentError && (
          <p className="error small" role="alert">
            {commentError}
          </p>
        )}

        {comments === null ? (
          <p className="loading">불러오는 중…</p>
        ) : comments.length === 0 ? (
          <p className="comments-empty muted">아직 댓글이 없어요. 첫 댓글을 남겨 보세요.</p>
        ) : (
          <ul className="comment-list">
            {comments.map((c) => (
              <CommentItem
                key={c.id}
                comment={c}
                replyingTo={replyingTo}
                editing={editing}
                setReplyingTo={setReplyingTo}
                setEditing={setEditing}
                onReply={(parentId, content) => handleCreateComment(content, parentId)}
                onEdit={handleEditComment}
                onDelete={handleDeleteComment}
                onReport={(id) => setReport({ type: 'COMMENT', id })}
              />
            ))}
          </ul>
        )}
      </section>

      {report && <ReportDialog targetType={report.type} targetId={report.id} onClose={() => setReport(null)} />}
    </section>
  );
}
