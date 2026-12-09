import { api } from './client';

/** yyyy-MM-dd. 미정이면 null */
export type DateString = string | null;

export interface VisaType {
  id: number;
  code: string;
  name: string;
  description: string | null;
  countryCode: string;
  countryName: string;
  /** 이 비자의 할 일이 실제로 쓰는 기준일(서버 고정 순서). 빈 배열이면 기준일이 필요 없는 비자 */
  baseDateTypes: BaseDateTypeCode[];
}

export type BaseDateTypeCode = 'DEPARTURE' | 'ENTRY' | 'MOVE_IN' | 'START_DATE' | 'RESIDENCE_EXPIRY';

export interface BaseDates {
  departureDate: DateString;
  entryDate: DateString;
  moveInDate: DateString;
  residenceExpiryDate: DateString;
  startDate: DateString;
}

export interface UserVisa {
  id: number;
  visaTypeId: number;
  visaTypeName: string;
  countryName: string;
  officeName: string | null;
  status: string;
  statusLabel: string;
  baseDates: BaseDates;
  baseDateTypes: BaseDateTypeCode[];
  createdAt: string;
}

export const EMPTY_BASE_DATES: BaseDates = {
  departureDate: null,
  entryDate: null,
  moveInDate: null,
  residenceExpiryDate: null,
  startDate: null,
};

export const BASE_DATE_LABELS: Record<keyof BaseDates, string> = {
  departureDate: '출국일',
  entryDate: '입국일',
  moveInDate: '전입일',
  residenceExpiryDate: '재류기간 만료일',
  startDate: '입사일',
};

/** 서버의 기준일 코드 → BaseDates 키 */
export const BASE_DATE_KEY_BY_TYPE: Record<BaseDateTypeCode, keyof BaseDates> = {
  DEPARTURE: 'departureDate',
  ENTRY: 'entryDate',
  MOVE_IN: 'moveInDate',
  START_DATE: 'startDate',
  RESIDENCE_EXPIRY: 'residenceExpiryDate',
};

/** 화면 표시 고정 순서 */
export const BASE_DATE_ORDER: (keyof BaseDates)[] = [
  'departureDate',
  'entryDate',
  'moveInDate',
  'startDate',
  'residenceExpiryDate',
];

/** 비자가 쓰는 기준일 키 목록(고정 순서) */
export function baseDateKeysOf(types: BaseDateTypeCode[] | undefined | null): (keyof BaseDates)[] {
  const used = new Set((types ?? []).map((t) => BASE_DATE_KEY_BY_TYPE[t]));
  return BASE_DATE_ORDER.filter((k) => used.has(k));
}

export function fetchVisaTypes() {
  return api.get<VisaType[]>('/api/visa-types');
}

export function fetchMyVisas() {
  return api.get<UserVisa[]>('/api/user-visas');
}

export function registerVisa(visaTypeId: number, baseDates: BaseDates) {
  return api.post<UserVisa>('/api/user-visas', { visaTypeId, baseDates });
}

export function updateBaseDates(userVisaId: number, baseDates: BaseDates) {
  return api.put<UserVisa>(`/api/user-visas/${userVisaId}/base-dates`, baseDates);
}
