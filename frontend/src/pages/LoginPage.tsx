import { useState, type FormEvent } from 'react';
import { Link, Navigate, useLocation } from 'react-router';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { ChevronRight } from '../components/Icons';
import Mei from '../components/Mei';

export default function LoginPage() {
  const { user, login } = useAuth();
  const location = useLocation();
  /** 로그인이 필요해 튕겨 온 경우의 원래 위치 */
  const from = (location.state as { from?: string } | null)?.from;

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  // 로그인되면(방금 로그인 포함) 원래 위치로, 없으면 관리자는 콘솔·일반 회원은 타임라인으로
  if (user) return <Navigate to={from ?? (user.role === 'ADMIN' ? '/admin' : '/timeline')} replace />;

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      // 이동은 위의 <Navigate>가 맡는다 (역할을 알아야 기본 위치가 정해진다)
      await login(email, password);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '로그인 중 오류가 발생했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="auth-wrap">
      <div className="page-hero auth-hero">
        <Mei size={84} />
        <div>
          <p className="eyebrow">다시 만나서 반가워요</p>
          <h1 className="headline sm">
            <em>로그인</em>하고 이어서 준비해요
          </h1>
        </div>
      </div>
      <div className="card auth-card">
      <form className="form" onSubmit={handleSubmit}>
        <label>
          이메일
          <input type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>
        <label>
          비밀번호
          <input
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
        </label>
        {error && <p className="error">{error}</p>}
        <button type="submit" className="btn btn-block" disabled={submitting}>
          <span>{submitting ? '로그인 중…' : '로그인'}</span>
          <ChevronRight />
        </button>
      </form>
      <p className="auth-switch">
        아직 계정이 없나요? <Link to="/signup">회원가입</Link>
      </p>
      </div>
    </section>
  );
}
