import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { ApiError } from '../api/client';
import { useAuth } from './AuthContext';

/** 백엔드 SignupRequest·PasswordChangeRequest 검증과 같은 규칙 (서버 검증이 최종) */
const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/;

/** 카드 사이 간격 (index.css를 건드리지 않기 위해 인라인 — React style은 CSP style-src에 걸리지 않는다) */
const CARD_GAP = { marginTop: 16 };

/** 내 정보 화면의 "계정" 섹션: 비밀번호 변경 + 회원 탈퇴 */
export default function AccountSection() {
  return (
    <>
      <PasswordChangeCard />
      <WithdrawCard />
    </>
  );
}

function PasswordChangeCard() {
  const { changePassword } = useAuth();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setDone(false);
    if (!PASSWORD_RULE.test(next)) {
      setError('새 비밀번호는 영문과 숫자를 포함해 8~64자로 입력해 주세요.');
      return;
    }
    if (next !== confirm) {
      setError('새 비밀번호 확인이 일치하지 않습니다.');
      return;
    }
    if (next === current) {
      setError('새 비밀번호가 현재 비밀번호와 같습니다.');
      return;
    }
    setSubmitting(true);
    try {
      await changePassword(current, next);
      setCurrent('');
      setNext('');
      setConfirm('');
      setDone(true);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.code === 'INVALID_PASSWORD'
            ? '현재 비밀번호가 올바르지 않습니다.'
            : err.message
          : '비밀번호를 변경하지 못했습니다.',
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="card" style={CARD_GAP}>
      <h2 className="card-title">비밀번호 변경</h2>
      <p className="card-sub">변경하면 이 기기를 뺀 다른 기기에서는 로그아웃돼요.</p>
      <form className="form" onSubmit={handleSubmit} style={CARD_GAP}>
        <label>
          현재 비밀번호
          <input
            type="password"
            autoComplete="current-password"
            value={current}
            onChange={(e) => setCurrent(e.target.value)}
            required
          />
        </label>
        <label>
          새 비밀번호
          <input
            type="password"
            autoComplete="new-password"
            value={next}
            onChange={(e) => setNext(e.target.value)}
            minLength={8}
            maxLength={64}
            required
          />
          <small className="muted">영문과 숫자를 포함해 8~64자</small>
        </label>
        <label>
          새 비밀번호 확인
          <input
            type="password"
            autoComplete="new-password"
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
            required
          />
        </label>
        {error && <p className="error">{error}</p>}
        {done && (
          <p className="toast-success" role="status">
            <span className="toast-check" aria-hidden="true">✓</span>
            <span>비밀번호를 변경했어요.</span>
          </p>
        )}
        <button type="submit" className="btn btn-block" disabled={submitting}>
          <span>{submitting ? '변경 중…' : '비밀번호 변경'}</span>
        </button>
      </form>
    </div>
  );
}

function WithdrawCard() {
  const { withdraw } = useAuth();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [password, setPassword] = useState('');
  const [agreed, setAgreed] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  function close() {
    setOpen(false);
    setPassword('');
    setAgreed(false);
    setError(null);
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (!agreed) {
      setError('안내 내용을 확인했다면 체크해 주세요.');
      return;
    }
    setSubmitting(true);
    try {
      await withdraw(password);
      navigate('/', { replace: true });
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.code === 'INVALID_PASSWORD'
            ? '비밀번호가 올바르지 않습니다.'
            : err.message
          : '탈퇴를 처리하지 못했습니다.',
      );
      setSubmitting(false);
    }
  }

  return (
    <div className="card" style={CARD_GAP}>
      <h2 className="card-title">회원 탈퇴</h2>
      {!open ? (
        <div className="account-row">
          <span className="muted">탈퇴하면 계정을 되돌릴 수 없어요.</span>
          <button type="button" className="text-btn" onClick={() => setOpen(true)}>
            탈퇴하기
          </button>
        </div>
      ) : (
        <form className="form" onSubmit={handleSubmit} style={CARD_GAP}>
          <div className="error" role="alert">
            탈퇴하면 이메일·닉네임·프로필 정보가 삭제되고 모든 기기에서 로그아웃돼요. 등록한 비자와 준비 기록도 더 이상
            볼 수 없고, 되돌릴 수 없어요. 같은 이메일로는 새로 가입할 수 있어요.
          </div>
          <label>
            비밀번호 확인
            <input
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </label>
          <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 600 }}>
            <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} />
            위 내용을 확인했고 탈퇴에 동의해요
          </label>
          {error && <p className="error">{error}</p>}
          <button type="submit" className="btn btn-block" disabled={submitting || !agreed || !password}>
            <span>{submitting ? '처리 중…' : '탈퇴하기'}</span>
          </button>
          <button type="button" className="btn btn-secondary btn-block" onClick={close} disabled={submitting}>
            <span>취소</span>
          </button>
        </form>
      )}
    </div>
  );
}
