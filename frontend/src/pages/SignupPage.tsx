import { useState, type FormEvent } from 'react';
import { Link, Navigate, useNavigate } from 'react-router';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { ChevronRight } from '../components/Icons';
import Mei from '../components/Mei';

/** 백엔드 SignupRequest 검증과 같은 규칙 (서버 검증이 최종) */
const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/;

export default function SignupPage() {
  const { user, signup } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [nickname, setNickname] = useState('');
  const [password, setPassword] = useState('');
  const [passwordConfirm, setPasswordConfirm] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (user) return <Navigate to="/timeline" replace />;

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);

    if (!PASSWORD_RULE.test(password)) {
      setError('비밀번호는 영문과 숫자를 포함해 8~64자로 입력해 주세요.');
      return;
    }
    if (password !== passwordConfirm) {
      setError('비밀번호 확인이 일치하지 않습니다.');
      return;
    }

    setSubmitting(true);
    try {
      await signup({ email, password, nickname });
      navigate('/timeline', { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '회원가입 중 오류가 발생했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="auth-wrap">
      <div className="page-hero auth-hero">
        <Mei size={84} sparkles />
        <div>
          <p className="eyebrow">무료로 시작하기</p>
          <h1 className="headline sm">
            <em>회원가입</em>하고 메이를 만나요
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
          닉네임
          <input
            value={nickname}
            onChange={(e) => setNickname(e.target.value)}
            minLength={2}
            maxLength={20}
            required
          />
        </label>
        <label>
          비밀번호
          <input
            type="password"
            autoComplete="new-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
          <small className="muted">영문·숫자 포함 8자 이상</small>
        </label>
        <label>
          비밀번호 확인
          <input
            type="password"
            autoComplete="new-password"
            value={passwordConfirm}
            onChange={(e) => setPasswordConfirm(e.target.value)}
            required
          />
        </label>
        {error && <p className="error">{error}</p>}
        <button type="submit" className="btn btn-block" disabled={submitting}>
          <span>{submitting ? '가입 중…' : '가입하기'}</span>
          <ChevronRight />
        </button>
      </form>
      <p className="auth-switch">
        이미 계정이 있나요? <Link to="/login">로그인</Link>
      </p>
      </div>
    </section>
  );
}
