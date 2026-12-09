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
}

export interface BaseDates {
  departureDate: DateString;
  entryDate: DateString;
  moveInDate: DateString;
  residenceExpiryDate: DateString;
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
  createdAt: string;
}

export const EMPTY_BASE_DATES: BaseDates = {
  departureDate: null,
  entryDate: null,
  moveInDate: null,
  residenceExpiryDate: null,
};

export const BASE_DATE_LABELS: Record<keyof BaseDates, string> = {
  departureDate: '출국일',
  entryDate: '입국일',
  moveInDate: '전입일',
  residenceExpiryDate: '재류기간 만료일',
};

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
