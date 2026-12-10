import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import './admin.css';
import ErrorBoundary from './ErrorBoundary';
import { CloseIcon, DashboardIcon, DocIcon, ExitIcon, FlagIcon, HistoryIcon, LogoutIcon, MapPinIcon, MenuIcon, RulesIcon } from './Icons';

const MENU = [
  { to: '/admin', label: '대시보드', icon: <DashboardIcon size={20} />, end: true },
  { to: '/admin/reports', label: '신고 관리', icon: <FlagIcon size={20} /> },
  { to: '/admin/sources', label: '공식 문서', icon: <DocIcon size={20} /> },
  { to: '/admin/visa-rules', label: '비자 규칙', icon: <RulesIcon size={20} /> },
  { to: '/admin/offices', label: '공관', icon: <MapPinIcon size={20} /> },
  { to: '/admin/audit', label: '변경 이력', icon: <HistoryIcon size={20} /> },
];

/**
 * 관리자 콘솔 레이아웃 — 사용자 화면(헤더·하단 탭바)과 분리.
 * PC: 왼쪽 고정 사이드바. 모바일(≤767px): 상단 바의 햄버거로 사이드바를 연다.
 */
export default function AdminLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [menuOpen, setMenuOpen] = useState(false);

  // 페이지를 옮기면 모바일 메뉴를 닫는다
  useEffect(() => {
    setMenuOpen(false);
  }, [location.pathname]);

  // 모바일 메뉴가 열려 있으면 Esc로 닫기
  useEffect(() => {
    if (!menuOpen) return;
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setMenuOpen(false);
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [menuOpen]);

  async function handleLogout() {
    await logout();
    navigate('/');
  }

  return (
    <div className={`admin-shell ${menuOpen ? 'menu-open' : ''}`}>
      <a href="#admin-main" className="skip-link">
        본문으로 건너뛰기
      </a>

      <aside className="admin-sidebar" id="admin-sidebar" aria-label="관리자 메뉴">
        <div className="admin-brand">
          <Link to="/admin" className="admin-logo">
            Itteki <span>관리자</span>
          </Link>
          <button type="button" className="admin-icon-btn admin-close" aria-label="메뉴 닫기" onClick={() => setMenuOpen(false)}>
            <CloseIcon size={22} />
          </button>
        </div>
        <nav className="admin-nav">
          {MENU.map((m) => (
            <NavLink key={m.to} to={m.to} end={m.end} className={({ isActive }) => `admin-nav-item ${isActive ? 'active' : ''}`}>
              {m.icon}
              <span>{m.label}</span>
            </NavLink>
          ))}
        </nav>
        <div className="admin-nav-foot">
          <Link to="/" className="admin-nav-item">
            <ExitIcon size={20} />
            <span>사용자 화면으로</span>
          </Link>
          <button type="button" className="admin-nav-item" onClick={handleLogout}>
            <LogoutIcon size={20} />
            <span>로그아웃</span>
          </button>
        </div>
      </aside>
      {menuOpen && <div className="admin-scrim" aria-hidden="true" onClick={() => setMenuOpen(false)} />}

      <div className="admin-body">
        <header className="admin-topbar">
          <button
            type="button"
            className="admin-icon-btn admin-burger"
            aria-label="메뉴 열기"
            aria-expanded={menuOpen}
            aria-controls="admin-sidebar"
            onClick={() => setMenuOpen(true)}
          >
            <MenuIcon size={22} />
          </button>
          <Link to="/admin" className="admin-logo admin-topbar-logo">
            Itteki <span>관리자</span>
          </Link>
          <span className="admin-user">
            <span className="admin-role">ADMIN</span>
            {user?.nickname}
          </span>
        </header>
        <main id="admin-main" className="admin-main">
          <ErrorBoundary resetKey={location.key} homeHref="/admin">
            <Outlet />
          </ErrorBoundary>
        </main>
      </div>
    </div>
  );
}
