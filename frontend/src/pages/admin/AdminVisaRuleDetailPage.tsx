import { useCallback, useEffect, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { fetchAdminVisaTypes, type AdminVisaType } from '../../api/admin';
import { ActiveBadge, adminErrorMessage, useNotice } from '../../components/admin/AdminUi';
import PeriodsTab from '../../components/admin/PeriodsTab';
import StagesTab from '../../components/admin/StagesTab';
import TasksTab from '../../components/admin/TasksTab';
import VisaTypeFormDialog from '../../components/admin/VisaTypeFormDialog';
import { ChevronRight } from '../../components/Icons';

const TABS = [
  { key: 'stages', label: '단계' },
  { key: 'tasks', label: '할 일·서류' },
  { key: 'periods', label: '접수 기간' },
] as const;
type TabKey = (typeof TABS)[number]['key'];

export default function AdminVisaRuleDetailPage() {
  const { id: idParam } = useParams();
  const id = Number(idParam);
  const [params, setParams] = useSearchParams();
  const tab: TabKey = TABS.some((t) => t.key === params.get('tab')) ? (params.get('tab') as TabKey) : 'stages';
  const { setNotice, noticeView } = useNotice();

  const [visa, setVisa] = useState<AdminVisaType | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [editing, setEditing] = useState(false);

  const load = useCallback(async () => {
    try {
      const list = await fetchAdminVisaTypes();
      const found = list.find((v) => v.id === id);
      if (found) setVisa(found);
      else setError('비자 종류를 찾을 수 없어요.');
    } catch (err) {
      setError(adminErrorMessage(err, '비자 종류를 불러오지 못했어요.'));
    }
  }, [id]);

  useEffect(() => {
    if (!Number.isInteger(id)) {
      setError('비자 종류를 찾을 수 없어요.');
      return;
    }
    void load();
  }, [id, load]);

  if (error && !visa) {
    return (
      <div className="admin-page-wrap">
        <p className="error">{error}</p>
        <Link to="/admin/visa-rules" className="text-btn">
          목록으로
        </Link>
      </div>
    );
  }
  if (!visa) return <p className="loading">불러오는 중…</p>;

  return (
    <div className="admin-page-wrap">
      <nav className="admin-crumbs" aria-label="경로">
        <Link to="/admin/visa-rules">비자 규칙</Link>
        <ChevronRight size={14} />
        <span>{visa.name}</span>
      </nav>
      <div className="admin-page-head">
        <div>
          <h1 className="admin-page-title">
            {visa.name} <ActiveBadge active={visa.active} />
          </h1>
          <p className="admin-muted">
            {visa.countryName} · 코드 {visa.code} · 등록 사용자 {visa.userVisaCount.toLocaleString()}명
          </p>
        </div>
        <button type="button" className="btn btn-secondary btn-sm" onClick={() => setEditing(true)}>
          정보 수정
        </button>
      </div>

      <div className="segmented admin-tabs" role="tablist" aria-label="규칙 종류">
        {TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            aria-selected={tab === t.key}
            className={tab === t.key ? 'on' : ''}
            onClick={() => setParams({ tab: t.key }, { replace: true })}
          >
            {t.label}
          </button>
        ))}
      </div>

      {noticeView}

      {tab === 'stages' && <StagesTab visaTypeId={id} setNotice={setNotice} />}
      {tab === 'tasks' && <TasksTab visaTypeId={id} setNotice={setNotice} />}
      {tab === 'periods' && <PeriodsTab visaTypeId={id} setNotice={setNotice} />}

      {editing && (
        <VisaTypeFormDialog
          visaType={visa}
          onClose={() => setEditing(false)}
          onSaved={() => {
            setNotice('저장했어요.');
            void load();
          }}
        />
      )}
    </div>
  );
}
