import { Route, Routes } from 'react-router';
import RequireAuth from './auth/RequireAuth';
import Layout from './components/Layout';
import AiHubPage from './pages/ai/AiHubPage';
import AiPhrasePage from './pages/ai/AiPhrasePage';
import AiQnaPage from './pages/ai/AiQnaPage';
import AiWritingEditPage from './pages/ai/AiWritingEditPage';
import AiWritingListPage from './pages/ai/AiWritingListPage';
import AdminGate from './pages/admin/AdminGate';
import AdminDashboardPage from './pages/admin/AdminDashboardPage';
import AdminAuditPage from './pages/admin/AdminAuditPage';
import AdminOfficesPage from './pages/admin/AdminOfficesPage';
import AdminReportsPage from './pages/admin/AdminReportsPage';
import AdminSourceEditPage from './pages/admin/AdminSourceEditPage';
import AdminSourcesPage from './pages/admin/AdminSourcesPage';
import AdminVisaRuleDetailPage from './pages/admin/AdminVisaRuleDetailPage';
import AdminVisaRulesPage from './pages/admin/AdminVisaRulesPage';
import CommunityEditPage from './pages/community/CommunityEditPage';
import CommunityListPage from './pages/community/CommunityListPage';
import CommunityPostPage from './pages/community/CommunityPostPage';
import HomePage from './pages/HomePage';
import LoginPage from './pages/LoginPage';
import NotificationsPage from './pages/NotificationsPage';
import NotFoundPage from './pages/NotFoundPage';
import PhrasesPage from './pages/PhrasesPage';
import ProfilePage from './pages/ProfilePage';
import SignupPage from './pages/SignupPage';
import TimelinePage from './pages/TimelinePage';
import VisaRegisterPage from './pages/VisaRegisterPage';

/** 개발 모드에서만: 오류 화면을 눈으로 확인하는 경로. 프로덕션 빌드에서는 제거된다 */
const ErrorPreview = import.meta.env.DEV
  ? function ErrorPreview(): never {
      throw new Error('오류 화면 미리보기');
    }
  : null;

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="login" element={<LoginPage />} />
        <Route path="signup" element={<SignupPage />} />
        <Route element={<RequireAuth />}>
          <Route path="timeline" element={<TimelinePage />} />
          <Route path="visas/new" element={<VisaRegisterPage />} />
          <Route path="profile" element={<ProfilePage />} />
          <Route path="notifications" element={<NotificationsPage />} />
          <Route path="phrases" element={<PhrasesPage />} />
          <Route path="ai" element={<AiHubPage />} />
          <Route path="ai/qna" element={<AiQnaPage />} />
          <Route path="ai/writing" element={<AiWritingListPage />} />
          <Route path="ai/writing/:id" element={<AiWritingEditPage />} />
          <Route path="ai/phrase" element={<AiPhrasePage />} />
          <Route path="community" element={<CommunityListPage />} />
          <Route path="community/new" element={<CommunityEditPage />} />
          <Route path="community/:id" element={<CommunityPostPage />} />
          <Route path="community/:id/edit" element={<CommunityEditPage />} />
        </Route>
        {ErrorPreview && <Route path="__error-preview" element={<ErrorPreview />} />}
        <Route path="*" element={<NotFoundPage />} />
      </Route>
      {/* 관리자 콘솔: 사용자 헤더·탭바 없이 별도 레이아웃. ADMIN이 아니면(비로그인 포함) 404 */}
      <Route path="admin" element={<AdminGate />}>
        <Route index element={<AdminDashboardPage />} />
        <Route path="reports" element={<AdminReportsPage />} />
        <Route path="sources" element={<AdminSourcesPage />} />
        <Route path="sources/new" element={<AdminSourceEditPage />} />
        <Route path="sources/:id" element={<AdminSourceEditPage />} />
        <Route path="visa-rules" element={<AdminVisaRulesPage />} />
        <Route path="visa-rules/:id" element={<AdminVisaRuleDetailPage />} />
        <Route path="offices" element={<AdminOfficesPage />} />
        <Route path="audit" element={<AdminAuditPage />} />
        <Route path="*" element={<NotFoundPage homeTo="/admin" homeLabel="관리자 홈으로" />} />
      </Route>
    </Routes>
  );
}
