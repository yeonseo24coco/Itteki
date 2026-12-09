import { api } from './client';

export interface Option {
  code: string;
  label: string;
}

export interface ProfileOptions {
  regions: Option[];
  militaryStatuses: Option[];
}

export interface Profile {
  /** yyyy-MM-dd */
  birthDate: string | null;
  residenceRegion: string | null;
  residenceRegionLabel: string | null;
  militaryStatus: string | null;
  militaryStatusLabel: string | null;
}

export interface ProfileInput {
  birthDate: string | null;
  residenceRegion: string | null;
  militaryStatus: string | null;
}

export function fetchProfileOptions() {
  return api.get<ProfileOptions>('/api/profile/options');
}

export function fetchProfile() {
  return api.get<Profile>('/api/users/me/profile');
}

/** 저장하면 서버가 등록한 비자의 조건부 서류와 (신청 전 비자의) 관할 공관을 다시 맞춘다. */
export function updateProfile(input: ProfileInput) {
  return api.put<Profile>('/api/users/me/profile', input);
}

/** 거주지·병역 상태 중 하나라도 비어 있으면 서류/공관이 덜 정해진 상태 */
export function isProfileIncomplete(profile: Profile) {
  return profile.residenceRegion === null || profile.militaryStatus === null;
}
