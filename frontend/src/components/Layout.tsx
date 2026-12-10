import type { ReactNode } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import { NotificationProvider } from '../notifications/NotificationContext';
import ErrorBoundary from './ErrorBoundary';
import { CommunityIcon, HomeIcon, PhraseIcon, ShieldIcon, TimelineIcon, UserIcon } from './Icons';
import NotificationBell from './NotificationBell';
import SiteFooter from './SiteFooter';

function countLabel(n: number) {
  return n > 99 ? '99+' : String(n);
}

/** 모바일(≤767px) 하단 탭바 */
function TabBar() {
  // 알림은 모바일 헤더의 종 아이콘으로 들어간다
  const tabs: { to: string; label: string; icon: ReactNode; end?: boolean; badge?: number }[] = [
    { to: '/', label: '홈', icon: <HomeIcon />, end: true },
    { to: '/timeline', label: '타임라인', icon: <TimelineIcon /> },
    { to: '/phrases', label: '표현', icon: <PhraseIcon /> },
    { to: '/community', label: '커뮤니티', icon: <CommunityIcon /> },
    { to: '/profile', label: '내 정보', icon: <UserIcon /> },
  ];
  return (
    <nav className="tabbar" aria-label="주요 메뉴">
      {tabs.map((t) => (
        <NavLink key={t.to} to={t.to} end={t.end} className={({ isActive }) => `tab ${isActive ? 'active' : ''}`}>
          <span className="tab-icon">
            {t.icon}
            {t.badge ? (
              <span className="tab-badge" aria-label={`안 읽은 알림 ${t.badge}개`}>
                {countLabel(t.badge)}
              </span>
            ) : null}
          </span>
          <span className="tab-label">{t.label}</span>
        </NavLink>
      ))}
    </nav>
  );
}

/** children을 주면 Outlet 대신 그것을 보여 준다 (관리자 영역의 404처럼 라우트 밖에서 사용자 레이아웃을 쓸 때) */
export default function Layout({ children }: { children?: ReactNode }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  async function handleLogout() {
    await logout();
    navigate('/');
  }

  const navClass = ({ isActive }: { isActive: boolean }) => (isActive ? 'active' : '');

  return (
    <NotificationProvider>
      <div className="app-shell">
      <a href="#main" className="skip-link">
        본문으로 건너뛰기
      </a>
      <header className="app-header">
        <div className="app-header-inner">
          <Link to="/" className="logo" aria-label="Itteki 홈">
            Itteki<span className="logo-dot">.</span>
          </Link>
          <nav className="top-nav" aria-label="주요 메뉴">
            <NavLink to="/" end className={navClass}>
              홈
            </NavLink>
            <NavLink to="/timeline" className={navClass}>
              타임라인
            </NavLink>
            <NavLink to="/phrases" className={navClass}>
              일본어 표현
            </NavLink>
            <NavLink to="/ai" className={navClass}>
              AI 도우미
            </NavLink>
            <NavLink to="/community" className={navClass}>
              커뮤니티
            </NavLink>
            <NavLink to="/visas/new" className={navClass}>
              비자 등록
            </NavLink>
            {user && (
              <NavLink to="/profile" className={navClass}>
                내 정보
              </NavLink>
            )}
          </nav>
          <div className="header-actions">
            {user ? (
              <>
                {user.role === 'ADMIN' && (
                  <Link to="/admin" className="header-admin desktop-only" aria-label="관리자 콘솔" title="관리자 콘솔">
                    <ShieldIcon size={18} />
                    <span>관리자 콘솔</span>
                  </Link>
                )}
                <span className="header-user">{user.nickname}님</span>
                <button type="button" className="header-text-btn desktop-only" onClick={handleLogout}>
                  로그아웃
                </button>
                <NotificationBell />
              </>
            ) : (
              user === null && (
                <>
                  <Link to="/login" className="header-text-btn">
                    로그인
                  </Link>
                  <Link to="/signup" className="header-pill desktop-only">
                    회원가입
                  </Link>
                </>
              )
            )}
          </div>
        </div>
      </header>
      <main id="main" className="main">
        <ErrorBoundary resetKey={location.key}>{children ?? <Outlet />}</ErrorBoundary>
      </main>
      <SiteFooter />
      </div>
      <TabBar />
    </NotificationProvider>
  );
}
