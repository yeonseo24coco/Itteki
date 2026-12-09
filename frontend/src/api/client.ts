/**
 * 백엔드 ApiResponse<T> = { success, data, error } 를 풀어서 data만 돌려주는 fetch 래퍼.
 *
 * 인증 (JWT):
 * - access token은 이 모듈의 메모리 변수에만 둔다 (localStorage·쿠키에 저장하지 않음 → XSS로 영구 탈취 불가).
 *   /api/auth/** 외의 요청에 Authorization: Bearer 로 붙인다.
 * - refresh token은 서버가 HttpOnly 쿠키(Path=/api/auth)로 관리하므로 JS가 다루지 않는다.
 * - 401 TOKEN_EXPIRED(또는 토큰을 보냈는데 401)면 /api/auth/refresh 를 한 번만(single-flight) 호출하고
 *   원래 요청을 1회 재시도한다. refresh가 실패하면 로그아웃 상태로 바꾼다.
 */

export interface ApiErrorBody {
  code: string;
  message: string;
}

interface ApiResponse<T> {
  success: boolean;
  data?: T;
  error?: ApiErrorBody;
}

export class ApiError extends Error {
  constructor(
    public status: number,
    public code: string,
    message: string,
  ) {
    super(message);
  }
}

/** 백엔드 user.dto.UserResponse */
export interface User {
  id: number;
  email: string;
  nickname: string;
  role: 'USER' | 'ADMIN';
}

/** 백엔드 user.dto.TokenResponse (로그인·refresh·비밀번호 변경 응답) */
export interface AuthSession {
  accessToken: string;
  /** access token 유효기간(초) */
  expiresIn: number;
  user: User;
}

interface AuthListener {
  /** 조용한 refresh로 세션이 갱신됨 (닉네임 변경 등 반영) */
  onRefreshed: (user: User) => void;
  /** refresh 실패 → 로그아웃 상태 */
  onLost: () => void;
}

let accessToken: string | null = null;
let listener: AuthListener | null = null;
let refreshing: Promise<AuthSession> | null = null;

const AUTH_PATH = '/api/auth/';
const REFRESH_URL = '/api/auth/refresh';

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export function setAuthListener(next: AuthListener | null) {
  listener = next;
}

async function send(method: string, url: string, body: unknown, token: string | null) {
  const headers: Record<string, string> = {};
  let payload: BodyInit | undefined;
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  if (token && !url.startsWith(AUTH_PATH)) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  // same-origin: refresh 쿠키는 같은 출처 요청에만 실린다
  return fetch(url, { method, headers, body: payload, credentials: 'same-origin' });
}

async function parse<T>(res: Response): Promise<T> {
  const text = await res.text();
  let json: ApiResponse<T> | undefined;
  try {
    json = text ? JSON.parse(text) : undefined;
  } catch {
    json = undefined; // 프록시 오류 페이지 등 JSON이 아닌 응답
  }
  if (!res.ok || (json && !json.success)) {
    throw new ApiError(
      res.status,
      json?.error?.code ?? 'UNKNOWN',
      json?.error?.message ?? '요청을 처리하지 못했습니다.',
    );
  }
  return json?.data as T;
}

/**
 * refresh 쿠키로 새 access token을 받는다. 동시에 여러 번 불려도 요청은 한 번만 나간다(single-flight).
 * 여러 탭이 동시에 회전시키면 서버가 재사용(탈취)으로 판단하므로, 지원 브라우저에서는 Web Locks로 탭 간에도 직렬화한다.
 */
export function refreshSession(): Promise<AuthSession> {
  if (!refreshing) {
    refreshing = (async () => {
      const run = async () => parse<AuthSession>(await send('POST', REFRESH_URL, undefined, null));
      try {
        const session =
          typeof navigator !== 'undefined' && navigator.locks
            ? await navigator.locks.request('visamate-auth-refresh', run)
            : await run();
        accessToken = session.accessToken;
        return session;
      } catch (err) {
        accessToken = null;
        throw err;
      }
    })().finally(() => {
      refreshing = null;
    });
  }
  return refreshing;
}

async function request<T>(method: string, url: string, body?: unknown): Promise<T> {
  const isAuthCall = url.startsWith(AUTH_PATH);

  // 다른 요청이 refresh 중이면 끝날 때까지 기다렸다가 새 토큰으로 보낸다
  if (refreshing && !isAuthCall) await refreshing.catch(() => undefined);

  const sentToken = accessToken;
  const res = await send(method, url, body, sentToken);

  if (res.status === 401 && !isAuthCall && sentToken) {
    // 만료(TOKEN_EXPIRED)뿐 아니라 서버 키 교체 등으로 거부된 경우도 refresh로 복구를 시도한다
    let session: AuthSession;
    try {
      session = await refreshSession();
    } catch {
      listener?.onLost();
      return parse<T>(res);
    }
    listener?.onRefreshed(session.user);
    return parse<T>(await send(method, url, body, session.accessToken));
  }
  return parse<T>(res);
}

export const api = {
  get: <T>(url: string) => request<T>('GET', url),
  post: <T>(url: string, body?: unknown) => request<T>('POST', url, body),
  put: <T>(url: string, body?: unknown) => request<T>('PUT', url, body),
  patch: <T>(url: string, body?: unknown) => request<T>('PATCH', url, body),
  delete: <T>(url: string, body?: unknown) => request<T>('DELETE', url, body),
};
