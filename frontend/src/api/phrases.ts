import { api } from './client';

/** 백엔드 phrase dto 와 맞춘다. */
export interface PhraseCategory {
  code: string;
  label: string;
  count: number;
}

export interface Phrase {
  id: number;
  category: string;
  categoryLabel: string;
  /** 어떤 상황에서 쓰는 말인지 (한국어) */
  situation: string;
  korean: string;
  japanese: string;
  /** 히라가나 읽기 */
  reading: string;
  taskTemplateId: number | null;
  favorite: boolean;
}

export type PhraseFilter =
  | { kind: 'all' }
  | { kind: 'category'; category: string }
  | { kind: 'favorite' }
  | { kind: 'templates'; taskTemplateIds: number[] };

export function fetchPhraseCategories() {
  return api.get<PhraseCategory[]>('/api/phrases/categories');
}

export function fetchPhrases(filter: PhraseFilter = { kind: 'all' }) {
  switch (filter.kind) {
    case 'category':
      return api.get<Phrase[]>(`/api/phrases?category=${encodeURIComponent(filter.category)}`);
    case 'favorite':
      return api.get<Phrase[]>('/api/phrases?favorite=true');
    case 'templates':
      return api.get<Phrase[]>(`/api/phrases?taskTemplateIds=${filter.taskTemplateIds.join(',')}`);
    default:
      return api.get<Phrase[]>('/api/phrases');
  }
}

export function setPhraseFavorite(id: number, favorite: boolean) {
  const req = favorite
    ? api.put<{ favorite: boolean }>(`/api/phrases/${id}/favorite`)
    : api.delete<{ favorite: boolean }>(`/api/phrases/${id}/favorite`);
  return req.then((r) => r.favorite);
}
