import { useAuth } from '../../auth/AuthContext';
import AdminLayout from '../../components/AdminLayout';
import Layout from '../../components/Layout';
import NotFoundPage from '../NotFoundPage';

/**
 * /admin/** 가드. ADMIN이 아니면(비로그인 포함) 관리자 영역이 있다는 것도 드러내지 않도록
 * 로그인 화면이 아닌 사용자 레이아웃의 404 화면을 보여 준다.
 */
export default function AdminGate() {
  const { user } = useAuth();
  if (user === undefined) return <p className="loading">불러오는 중…</p>;
  if (!user || user.role !== 'ADMIN') {
    return (
      <Layout>
        <NotFoundPage />
      </Layout>
    );
  }
  return <AdminLayout />;
}
