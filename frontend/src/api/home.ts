import { api } from './client';
import type { Phrase } from './phrases';

/** 백엔드 home dto 와 맞춘다. 날짜·D-day는 모두 서버 계산값. */
export interface HomeVisa {
  id: number;
  visaTypeName: string;
  countryName: string;
  statusLabel: string;
  /** yyyy-MM-dd, 미정이면 null */
  departureDate: string | null;
  daysUntilDeparture: number | null;
}

export interface HomeTask {
  id: number;
  title: string;
  dueDate: string | null;
  daysLeft: number | null;
  overdue: boolean;
}

export interface HomeSummary {
  visa: HomeVisa | null;
  progress: { closed: number; total: number } | null;
  documents: { prepared: number; total: number } | null;
  upcomingTasks: HomeTask[];
}

export interface PopularPost {
  id: number;
  title: string;
  categoryLabel: string;
  likeCount: number;
  commentCount: number;
}

export interface NewsItem {
  title: string;
  link: string;
  source: string;
  publishedAt: string;
}

export interface HomeNews {
  items: NewsItem[];
  updatedAt: string;
  sample: boolean;
}

export interface ExchangeRate {
  currency: 'JPY';
  unit: number;
  krw: number;
  baseDate: string;
  source: string;
  sample: boolean;
}

export const fetchHomeSummary = () => api.get<HomeSummary>('/api/home/summary');
export const fetchPhraseOfTheDay = () => api.get<Phrase>('/api/home/phrase-of-the-day');
export const fetchPopularPosts = () => api.get<PopularPost[]>('/api/home/popular-posts');
export const fetchHomeNews = () => api.get<HomeNews>('/api/home/news');
export const fetchExchangeRate = () => api.get<ExchangeRate>('/api/home/exchange-rate');
