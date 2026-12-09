import { Link } from 'react-router';
import { useAuth } from '../auth/AuthContext';

const LINKS = [
  { to: '/', label: '홈' },
  { to: '/timeline', label: '타임라인' },
  { to: '/phrases', label: '일본어 표현' },
  { to: '/ai', label: 'AI 도우미' },
  { to: '/community', label: '커뮤니티' },
];

/** 사용자 화면 푸터. 관리자 콘솔(AdminLayout)에는 쓰지 않는다. */
export default function SiteFooter() {
  const { user } = useAuth();
  // 비로그인: 로그인 화면으로(관리자 계정이면 로그인 후 자동으로 /admin). 일반 회원: 숨김.
  const adminLink =
    user === null ? { to: '/login', label: '관리자 로그인' } : user?.role === 'ADMIN' ? { to: '/admin', label: '관리자 콘솔' } : null;

  return (
    <footer className="site-footer">
      <div className="site-footer-inner">
        <div className="site-footer-brand">
          <strong className="site-footer-logo">VisaMate</strong>
          <p>일본 비자 준비를 할 일·서류·마감일로 챙겨 주는 도우미</p>
        </div>
        <nav className="site-footer-links" aria-label="바로가기">
          {LINKS.map((l) => (
            <Link key={l.to} to={l.to}>
              {l.label}
            </Link>
          ))}
        </nav>
        <p className="site-footer-note">서비스의 비자 정보는 참고용이에요. 중요한 내용은 공식 안내를 꼭 확인하세요.</p>
        <div className="site-footer-bottom">
          <span>© 2026 VisaMate</span>
          {adminLink && (
            <Link to={adminLink.to} className="site-footer-admin">
              {adminLink.label}
            </Link>
          )}
        </div>
      </div>
    </footer>
  );
}
