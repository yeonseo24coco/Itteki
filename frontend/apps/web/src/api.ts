import { createApiClient, refresh as refreshApi, type TokenResponse } from '@visamate/shared'

// 액세스 토큰은 메모리에만 둔다 (localStorage에 두지 않음: XSS로 읽히지 않도록).
// 새로고침하면 사라지므로, 앱 시작 시 httpOnly 쿠키로 refresh를 한 번 시도해 세션을 복구한다.
let accessToken: string | null = null
let inFlightRefresh: Promise<TokenResponse | null> | null = null

export function setSession(tokens: TokenResponse | null) {
  accessToken = tokens?.accessToken ?? null
}

/** 동시에 여러 요청이 401을 받아도 refresh는 한 번만 보낸다. */
export function refreshSession(): Promise<TokenResponse | null> {
  if (!inFlightRefresh) {
    inFlightRefresh = refreshApi(api)
      .then((tokens) => {
        setSession(tokens)
        return tokens
      })
      .catch(() => {
        setSession(null)
        return null
      })
      .finally(() => {
        inFlightRefresh = null
      })
  }
  return inFlightRefresh
}

// 웹은 같은 출처(/api → Vite 프록시 또는 운영 리버스 프록시)로 호출한다.
export const api = createApiClient({
  baseUrl: '',
  clientType: 'web',
  getAccessToken: () => accessToken,
  refreshAccessToken: async () => (await refreshSession())?.accessToken ?? null,
})
