// 웹·앱이 함께 쓰는 API 클라이언트.
// 백엔드의 ApiResponse<T> = { success, data, error } 형식에 맞춘다.
// 이후 OpenAPI에서 생성한 타입(openapi-typescript)으로 응답 타입을 교체한다.

export interface ApiErrorBody {
  code: string;
  message: string;
}

export interface ApiResponse<T> {
  success: boolean;
  data: T | null;
  error: ApiErrorBody | null;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export interface ApiClientOptions {
  /** 웹은 '' (Vite 프록시), 앱은 서버 주소 */
  baseUrl: string;
  /** 'mobile'이면 X-Client-Type 헤더를 붙여 리프레시 토큰을 본문으로 주고받는다 */
  clientType?: 'web' | 'mobile';
  /** 현재 액세스 토큰 */
  getAccessToken?: () => string | null;
  /**
   * 401을 받았을 때 한 번 호출된다. 새 액세스 토큰을 돌려주면 원래 요청을 재시도하고,
   * null이면 로그아웃 상태로 본다.
   */
  refreshAccessToken?: () => Promise<string | null>;
}

interface RequestOptions extends RequestInit {
  /** 401 시 토큰 재발급 후 재시도할지 (인증 API 자체에는 false) */
  retryOnUnauthorized?: boolean;
}

export function createApiClient(options: ApiClientOptions) {
  const { baseUrl, clientType = 'web', getAccessToken, refreshAccessToken } = options;

  async function send<T>(path: string, init: RequestOptions, token: string | null): Promise<T> {
    const headers = new Headers(init.headers);
    if (init.body !== undefined && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    if (clientType === 'mobile') headers.set('X-Client-Type', 'mobile');
    if (token) headers.set('Authorization', `Bearer ${token}`);

    // credentials: 'include' → 웹에서 httpOnly 리프레시 쿠키가 오가도록
    const res = await fetch(`${baseUrl}${path}`, { ...init, headers, credentials: 'include' });
    let body: ApiResponse<T> | null = null;
    try {
      body = (await res.json()) as ApiResponse<T>;
    } catch {
      // JSON이 아닌 응답 (프록시 오류 등)
    }

    if (!res.ok || !body?.success) {
      throw new ApiError(
        res.status,
        body?.error?.code ?? 'NETWORK_ERROR',
        body?.error?.message ?? `요청에 실패했습니다 (${res.status})`,
      );
    }
    return body.data as T;
  }

  async function request<T>(path: string, init: RequestOptions = {}): Promise<T> {
    const { retryOnUnauthorized = true, ...rest } = init;
    const token = getAccessToken?.() ?? null;
    try {
      return await send<T>(path, rest, token);
    } catch (e) {
      const canRetry = retryOnUnauthorized && refreshAccessToken && e instanceof ApiError && e.status === 401;
      if (!canRetry) throw e;
      const fresh = await refreshAccessToken();
      if (!fresh) throw e;
      return send<T>(path, rest, fresh);
    }
  }

  const json = (data: unknown) => (data === undefined ? undefined : JSON.stringify(data));

  return {
    get: <T>(path: string, init?: RequestOptions) => request<T>(path, init),
    post: <T>(path: string, data?: unknown, init?: RequestOptions) =>
      request<T>(path, { ...init, method: 'POST', body: json(data) }),
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;
