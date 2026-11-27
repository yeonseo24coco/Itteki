import { useEffect, useState } from 'react'
import { getMe, logout, type UserResponse } from '@visamate/shared'
import { api, refreshSession, setSession } from './api'
import { AuthPanel } from './AuthPanel'

type Session = { kind: 'loading' } | { kind: 'guest' } | { kind: 'user'; user: UserResponse }

function App() {
  const [session, setSessionState] = useState<Session>({ kind: 'loading' })

  // 새로고침 후에도 httpOnly 쿠키가 살아 있으면 세션을 복구한다.
  useEffect(() => {
    refreshSession().then((tokens) =>
      setSessionState(tokens ? { kind: 'user', user: tokens.user } : { kind: 'guest' }),
    )
  }, [])

  async function handleLogout() {
    await logout(api).catch(() => undefined)
    setSession(null)
    setSessionState({ kind: 'guest' })
  }

  async function handleReloadMe() {
    const user = await getMe(api)
    setSessionState({ kind: 'user', user })
  }

  return (
    <main>
      <h1>VisaMate</h1>
      <p>일본 워킹홀리데이·취업·유학 준비를 날짜 몇 개로 정리합니다.</p>

      {session.kind === 'loading' && <p>불러오는 중…</p>}
      {session.kind === 'guest' && (
        <AuthPanel onAuthenticated={(tokens) => setSessionState({ kind: 'user', user: tokens.user })} />
      )}
      {session.kind === 'user' && (
        <section className="card">
          <p>
            <strong>{session.user.nickname}</strong>님, 안녕하세요. ({session.user.email})
          </p>
          <div className="row">
            <button type="button" onClick={handleReloadMe}>내 정보 새로고침</button>
            <button type="button" className="secondary" onClick={handleLogout}>로그아웃</button>
          </div>
        </section>
      )}
    </main>
  )
}

export default App
