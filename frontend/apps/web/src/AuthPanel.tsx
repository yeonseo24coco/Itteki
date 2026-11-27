import { useState, type FormEvent } from 'react'
import { ApiError, login, signup, type TokenResponse } from '@visamate/shared'
import { api, setSession } from './api'

interface Props {
  onAuthenticated: (tokens: TokenResponse) => void
}

export function AuthPanel({ onAuthenticated }: Props) {
  const [mode, setMode] = useState<'login' | 'signup'>('login')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [nickname, setNickname] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    setError(null)
    setPending(true)
    try {
      const tokens =
        mode === 'login'
          ? await login(api, { email, password })
          : await signup(api, { email, password, nickname })
      setSession(tokens)
      onAuthenticated(tokens)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '요청에 실패했습니다.')
    } finally {
      setPending(false)
    }
  }

  return (
    <form className="auth" onSubmit={handleSubmit}>
      <h2>{mode === 'login' ? '로그인' : '회원가입'}</h2>
      <label>
        이메일
        <input type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
      </label>
      <label>
        비밀번호
        <input
          type="password"
          autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
          required
          minLength={mode === 'signup' ? 8 : undefined}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
      </label>
      {mode === 'signup' && (
        <label>
          닉네임
          <input required maxLength={20} value={nickname} onChange={(e) => setNickname(e.target.value)} />
        </label>
      )}
      {error && <p className="error" role="alert">{error}</p>}
      <button type="submit" disabled={pending}>
        {mode === 'login' ? '로그인' : '가입하기'}
      </button>
      <button
        type="button"
        className="link"
        onClick={() => {
          setMode(mode === 'login' ? 'signup' : 'login')
          setError(null)
        }}
      >
        {mode === 'login' ? '처음이신가요? 회원가입' : '이미 계정이 있어요. 로그인'}
      </button>
    </form>
  )
}
