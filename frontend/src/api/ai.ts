import { ApiError, api } from './client';

/** 백엔드 ai dto 와 맞춘다 (M6 AI 도우미). */

/** 입력 제한 — 서버도 같은 값으로 검증한다 */
export const AI_LIMITS = {
  question: 500,
  situation: 200,
  writing: 5000,
} as const;

export interface AiUsage {
  used: number;
  limit: number;
  remaining: number;
}

export interface AiSource {
  id: number;
  title: string;
  url: string;
}

export interface QnaAnswer {
  historyId: number;
  answer: string;
  /** false면 공식 자료로 답하기 어려운 질문 (메이가 걱정 톤) */
  answerable: boolean;
  sources: AiSource[];
  remaining: number;
}

export interface QnaHistoryItem {
  id: number;
  question: string;
  answer: string;
  answerable: boolean;
  sources: AiSource[];
  createdAt: string;
}

export interface QnaHistoryPage {
  items: QnaHistoryItem[];
  hasNext: boolean;
}

export type WritingType = 'REASON_LETTER' | 'ACTIVITY_PLAN';

export const WRITING_TYPE_LABELS: Record<WritingType, string> = {
  REASON_LETTER: '이유서',
  ACTIVITY_PLAN: '계획서',
};

export interface WritingSummary {
  id: number;
  writingType: WritingType;
  writingTypeLabel: string;
  title: string;
  revision: number;
  reviewed: boolean;
  updatedAt: string;
}

export interface WritingFeedback {
  summary: string;
  strengths: string[];
  improvements: { point: string; suggestion: string }[];
}

export interface Writing {
  id: number;
  writingType: WritingType;
  writingTypeLabel: string;
  content: string;
  revision: number;
  /** 수정하면 서버가 null로 비운다 */
  feedback: WritingFeedback | null;
  updatedAt: string;
}

export interface GeneratedPhrase {
  japanese: string;
  reading: string;
  korean: string;
  note: string | null;
  /** 같은 상황을 이미 물어본 적 있어 저장된 답 (횟수 차감 없음) */
  cached: boolean;
  remaining: number;
}

export function fetchAiUsage() {
  return api.get<AiUsage>('/api/ai/usage');
}

export function askQuestion(question: string, userVisaId?: number) {
  return api.post<QnaAnswer>('/api/ai/qna', userVisaId ? { question, userVisaId } : { question });
}

export function fetchQnaHistory(page = 0, size = 20) {
  return api.get<QnaHistoryPage>(`/api/ai/qna/history?page=${page}&size=${size}`);
}

export function fetchWritings() {
  return api.get<WritingSummary[]>('/api/ai/writings');
}

export function createWriting(writingType: WritingType, content: string, userVisaId?: number) {
  return api.post<Writing>('/api/ai/writings', userVisaId ? { writingType, content, userVisaId } : { writingType, content });
}

export function fetchWriting(id: number) {
  return api.get<Writing>(`/api/ai/writings/${id}`);
}

export function updateWriting(id: number, content: string) {
  return api.put<Writing>(`/api/ai/writings/${id}`, { content });
}

export function reviewWriting(id: number) {
  return api.post<Writing>(`/api/ai/writings/${id}/review`);
}

export function generatePhrase(situation: string) {
  return api.post<GeneratedPhrase>('/api/ai/phrases', { situation });
}

export const LIMIT_EXCEEDED_MESSAGE = '오늘 질문을 다 썼어요. 내일 다시 만나요';

export function isLimitExceeded(err: unknown) {
  return err instanceof ApiError && err.code === 'AI_DAILY_LIMIT_EXCEEDED';
}

/** AI 호출 실패 → 사용자에게 보여 줄 문구 */
export function aiErrorMessage(err: unknown, fallback = '잠시 후 다시 시도해 주세요.'): string {
  if (!(err instanceof ApiError)) return `연결이 원활하지 않아요. ${fallback}`;
  switch (err.code) {
    case 'AI_DAILY_LIMIT_EXCEEDED':
      return LIMIT_EXCEEDED_MESSAGE;
    case 'AI_RESPONSE_INVALID':
      return `메이가 답을 제대로 정리하지 못했어요. ${fallback}`;
    case 'AI_UNAVAILABLE':
      return `메이가 지금 잠깐 자리를 비웠어요. ${fallback}`;
    case 'INVALID_INPUT':
      return err.message || '입력한 내용을 다시 확인해 주세요.';
    default:
      return err.message || fallback;
  }
}

/** 출처 링크는 http/https만 허용 (javascript: 등 차단) */
export function safeHttpUrl(url: string): string | null {
  try {
    const u = new URL(url);
    return u.protocol === 'http:' || u.protocol === 'https:' ? u.href : null;
  } catch {
    return null;
  }
}
