import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import AccountSection from '../auth/AccountSection';
import { ApiError } from '../api/client';
import { ChevronRight, ShieldIcon } from '../components/Icons';
import { fetchProfile, fetchProfileOptions, updateProfile, type ProfileInput, type ProfileOptions } from '../api/profile';

const EMPTY: ProfileInput = { birthDate: null, residenceRegion: null, militaryStatus: null };

export default function ProfilePage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  async function handleLogout() {
    await logout();
    navigate('/');
  }

  const [options, setOptions] = useState<ProfileOptions | null>(null);
  const [form, setForm] = useState<ProfileInput | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    Promise.all([fetchProfileOptions(), fetchProfile()])
      .then(([opts, profile]) => {
        setOptions(opts);
        setForm({
          birthDate: profile?.birthDate ?? null,
          residenceRegion: profile?.residenceRegion ?? null,
          militaryStatus: profile?.militaryStatus ?? null,
        });
      })
      .catch((err) => {
        setError(err instanceof ApiError ? err.message : '내 정보를 불러오지 못했습니다.');
        setForm(EMPTY);
      });
  }, []);

  function change(patch: Partial<ProfileInput>) {
    setForm((prev) => ({ ...(prev ?? EMPTY), ...patch }));
    setSaved(false);
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!form) return;
    setError(null);
    setSaved(false);
    setSubmitting(true);
    try {
      const profile = await updateProfile(form);
      setForm({
        birthDate: profile.birthDate,
        residenceRegion: profile.residenceRegion,
        militaryStatus: profile.militaryStatus,
      });
      setSaved(true);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '저장하지 못했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  if (form === null) return <p className="loading">불러오는 중…</p>;

  return (
    <section className="profile-page">
      <div className="page-head">
        <div>
          <p className="eyebrow">{user ? `${user.nickname}님의 정보` : '내 정보'}</p>
          <h1 className="page-title">내 정보</h1>
          <p className="page-sub">
            거주지와 병역 상태에 따라 준비 서류와 관할 공관이 달라져요. 모르는 항목은 비워 두고 나중에 입력해도 돼요.
          </p>
        </div>
      </div>

      <div className="card">
      <form className="form" onSubmit={handleSubmit}>
        <label>
          생년월일
          <input
            type="date"
            value={form.birthDate ?? ''}
            onChange={(e) => change({ birthDate: e.target.value || null })}
          />
        </label>

        <label>
          거주지
          <select
            value={form.residenceRegion ?? ''}
            onChange={(e) => change({ residenceRegion: e.target.value || null })}
            disabled={!options}
          >
            <option value="">선택 안 함</option>
            {options?.regions.map((o) => (
              <option key={o.code} value={o.code}>
                {o.label}
              </option>
            ))}
          </select>
          <small className="muted">주민등록상 주소 기준 — 관할 공관이 정해져요</small>
        </label>

        <label>
          병역 상태
          <select
            value={form.militaryStatus ?? ''}
            onChange={(e) => change({ militaryStatus: e.target.value || null })}
            disabled={!options}
          >
            <option value="">선택 안 함</option>
            {options?.militaryStatuses.map((o) => (
              <option key={o.code} value={o.code}>
                {o.label}
              </option>
            ))}
          </select>
          <small className="muted">병역 관련 서류가 필요한지 판단하는 데 쓰여요</small>
        </label>

        {error && <p className="error">{error}</p>}
        {saved && (
          <p className="toast-success" role="status">
            <span className="toast-check" aria-hidden="true">✓</span>
            <span>
              저장했어요. 등록한 비자의 서류와 관할 공관에 반영됐어요. <Link to="/timeline">타임라인 보기</Link>
            </span>
          </p>
        )}
        <button type="submit" className="btn btn-block" disabled={submitting || !options}>
          <span>{submitting ? '저장 중…' : '저장'}</span>
        </button>
      </form>
      </div>

      {user?.role === 'ADMIN' && (
        <Link to="/admin" className="banner">
          <span className="menu-icon">
            <ShieldIcon />
          </span>
          <span className="banner-text">
            <small>관리자</small>
            <strong>관리자 콘솔</strong>
          </span>
          <ChevronRight />
        </Link>
      )}

      <h2 className="section-title" style={{ marginTop: 32 }}>
        계정
      </h2>
      <AccountSection />

      <div className="account-row">
        {user && <span className="muted">{user.email}</span>}
        <button type="button" className="text-btn" onClick={handleLogout}>
          로그아웃
        </button>
      </div>
    </section>
  );
}
