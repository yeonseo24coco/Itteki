import type { ApiClient } from './api';
import type { LoginRequest, SignupRequest, TokenResponse, UserResponse } from './types';

// 인증 API는 401이어도 재발급-재시도를 하지 않는다 (무한 루프 방지).
const noRetry = { retryOnUnauthorized: false } as const;

export const signup = (client: ApiClient, req: SignupRequest) =>
  client.post<TokenResponse>('/api/v1/auth/signup', req, noRetry);

export const login = (client: ApiClient, req: LoginRequest) =>
  client.post<TokenResponse>('/api/v1/auth/login', req, noRetry);

/** 웹: 쿠키로 재발급. 앱: refreshToken을 넘긴다. */
export const refresh = (client: ApiClient, refreshToken?: string) =>
  client.post<TokenResponse>(
    '/api/v1/auth/refresh',
    refreshToken ? { refreshToken } : undefined,
    noRetry,
  );

export const logout = (client: ApiClient, refreshToken?: string) =>
  client.post<null>('/api/v1/auth/logout', refreshToken ? { refreshToken } : undefined, noRetry);

export const getMe = (client: ApiClient) => client.get<UserResponse>('/api/v1/users/me');
