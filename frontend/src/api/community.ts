import { ApiError, api } from './client';

/** 백엔드 community dto 와 맞춘다. 라벨은 서버가 한국어로 만든다. */
export interface CodeLabel {
  code: string;
  label: string;
}

export type PostStatus = 'ACTIVE' | 'HIDDEN' | 'DELETED';
export type ReportTargetType = 'POST' | 'COMMENT';

export interface PostSummary {
  id: number;
  category: string;
  categoryLabel: string;
  title: string;
  excerpt: string;
  authorNickname: string;
  likeCount: number;
  commentCount: number;
  viewCount: number;
  /** ISO LocalDateTime (타임존 없음, 서버 로컬 시각) */
  createdAt: string;
  mine: boolean;
}

export interface PostPage {
  items: PostSummary[];
  hasNext: boolean;
}

export interface PostDetail {
  id: number;
  category: string;
  categoryLabel: string;
  title: string;
  content: string;
  status: PostStatus;
  authorNickname: string;
  mine: boolean;
  liked: boolean;
  likeCount: number;
  commentCount: number;
  viewCount: number;
  createdAt: string;
  updatedAt: string;
  edited: boolean;
}

export interface PostInput {
  category: string;
  title: string;
  content: string;
}

export interface Comment {
  id: number;
  /** 삭제·숨김 댓글이면 null */
  content: string | null;
  deleted: boolean;
  hidden: boolean;
  authorNickname: string;
  mine: boolean;
  createdAt: string;
  replies: Comment[];
}

export interface LikeState {
  liked: boolean;
  likeCount: number;
}

export interface ReportInput {
  targetType: ReportTargetType;
  targetId: number;
  reason: string;
  detail?: string;
}

export const COMMUNITY_LIMITS = { title: 200, content: 10000, comment: 1000, reportDetail: 500 } as const;

export const fetchPostCategories = () => api.get<CodeLabel[]>('/api/posts/categories');

export const fetchReportReasons = () => api.get<CodeLabel[]>('/api/reports/reasons');

export function fetchPosts(params: { category?: string; q?: string; page?: number; size?: number }) {
  const sp = new URLSearchParams();
  if (params.category) sp.set('category', params.category);
  if (params.q) sp.set('q', params.q);
  sp.set('page', String(params.page ?? 0));
  sp.set('size', String(params.size ?? 20));
  return api.get<PostPage>(`/api/posts?${sp.toString()}`);
}

export const fetchPost = (id: number) => api.get<PostDetail>(`/api/posts/${id}`);

export const createPost = (input: PostInput) => api.post<PostDetail>('/api/posts', input);

export const updatePost = (id: number, input: PostInput) => api.put<PostDetail>(`/api/posts/${id}`, input);

export const deletePost = (id: number) => api.delete<void>(`/api/posts/${id}`);

export const likePost = (id: number) => api.put<LikeState>(`/api/posts/${id}/like`);

export const unlikePost = (id: number) => api.delete<LikeState>(`/api/posts/${id}/like`);

export const fetchComments = (postId: number) => api.get<Comment[]>(`/api/posts/${postId}/comments`);

export const createComment = (postId: number, content: string, parentId?: number) =>
  api.post<Comment>(`/api/posts/${postId}/comments`, parentId ? { content, parentId } : { content });

export const updateComment = (id: number, content: string) => api.put<Comment>(`/api/comments/${id}`, { content });

export const deleteComment = (id: number) => api.delete<void>(`/api/comments/${id}`);

export const createReport = (input: ReportInput) => api.post<unknown>('/api/reports', input);

export function isAlreadyReported(err: unknown) {
  return err instanceof ApiError && (err.code === 'ALREADY_REPORTED' || err.status === 409);
}

export function errorMessage(err: unknown, fallback: string) {
  return err instanceof ApiError && err.code !== 'UNKNOWN' ? err.message : fallback;
}

const dateTimeFormat = new Intl.DateTimeFormat('ko-KR', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  hour: 'numeric',
  minute: '2-digit',
});
const shortDate = new Intl.DateTimeFormat('ko-KR', { month: 'numeric', day: 'numeric' });
const shortDateYear = new Intl.DateTimeFormat('ko-KR', { year: '2-digit', month: 'numeric', day: 'numeric' });

/** 서버의 LocalDateTime(타임존 없음)은 브라우저 로컬 시각으로 해석된다 */
function parse(value: string) {
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? null : d;
}

export function formatDateTime(value: string) {
  const d = parse(value);
  return d ? dateTimeFormat.format(d) : value;
}

/** 목록용: 방금 · N분 전 · N시간 전 · 날짜 */
export function formatRelative(value: string) {
  const d = parse(value);
  if (!d) return value;
  const diff = (Date.now() - d.getTime()) / 1000;
  if (diff < 60) return '방금';
  if (diff < 3600) return `${Math.floor(diff / 60)}분 전`;
  if (diff < 86400) return `${Math.floor(diff / 3600)}시간 전`;
  if (diff < 86400 * 7) return `${Math.floor(diff / 86400)}일 전`;
  return d.getFullYear() === new Date().getFullYear() ? shortDate.format(d) : shortDateYear.format(d);
}
