import { Navigate, Outlet, useLocation } from 'react-router';
import { useAuth } from './AuthContext';

/** 로그인이 필요한 라우트를 감싼다. 비로그인이면 로그인 화면으로 보내고, 로그인 후 원래 위치로 돌아온다. */
export default function RequireAuth() {
  const { user } = useAuth();
  const location = useLocation();

  if (user === undefined) return <p>불러오는 중…</p>;
  if (user === null) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return <Outlet />;
}
