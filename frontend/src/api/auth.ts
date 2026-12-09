import { api, refreshSession, setAccessToken, type AuthSession, type User } from './client';

export type { AuthSession, User };

export interface SignupInput {
  email: string;
  password: string;
  nickname: string;
}

export function signup(input: SignupInput) {
  return api.post<User>('/api/auth/signup', input);
}

/** 성공하면 access token을 메모리에 보관하고 세션(사용자 포함)을 돌려준다. refresh token은 HttpOnly 쿠키로 설정된다. */
export async function login(email: string, password: string): Promise<AuthSession> {
  const session = await api.post<AuthSession>('/api/auth/login', { email, password });
  setAccessToken(session.accessToken);
  return session;
}

/** 새로고침 후 로그인 복원 (refresh 쿠키가 없거나 만료면 ApiError 401) */
export function restoreSession(): Promise<AuthSession> {
  return refreshSession();
}

/** 서버 실패와 상관없이 이 탭의 access token은 버린다 */
export async function logout() {
  try {
    await api.post<void>('/api/auth/logout');
  } finally {
    setAccessToken(null);
  }
}

export function fetchMe() {
  return api.get<User>('/api/users/me');
}

/** 비밀번호 변경. 다른 기기는 로그아웃되고 이 기기는 새 토큰을 받는다 */
export async function changePassword(currentPassword: string, newPassword: string): Promise<AuthSession> {
  const session = await api.put<AuthSession>('/api/users/me/password', { currentPassword, newPassword });
  setAccessToken(session.accessToken);
  return session;
}

/** 회원 탈퇴 (비밀번호 확인) */
export async function withdraw(password: string) {
  await api.delete<void>('/api/users/me', { password });
  setAccessToken(null);
}
