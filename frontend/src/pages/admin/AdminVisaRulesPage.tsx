import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { fetchAdminVisaTypes, setVisaTypeActive, type AdminVisaType } from '../../api/admin';
import { ActiveBadge, adminErrorMessage, useNotice } from '../../components/admin/AdminUi';
import VisaTypeFormDialog from '../../components/admin/VisaTypeFormDialog';
import { PlusIcon } from '../../components/Icons';

export default function AdminVisaRulesPage() {
  const { setNotice, noticeView } = useNotice();
  const [items, setItems] = useState<AdminVisaType[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);
  const [busyId, setBusyId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      setItems(await fetchAdminVisaTypes());
    } catch (err) {
      setItems((prev) => prev ?? []);
      setError(adminErrorMessage(err, '비자 종류를 불러오지 못했어요.'));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function toggle(v: AdminVisaType) {
    const next = !v.active;
    const msg = next
      ? `"${v.name}"을(를) 다시 활성화할까요? 신규 등록자가 고를 수 있게 돼요.`
      : `"${v.name}"을(를) 비활성화할까요? 신규 등록자는 고를 수 없고, 이미 등록한 ${v.userVisaCount}명은 그대로 이용해요.`;
    if (!window.confirm(msg)) return;
    setBusyId(v.id);
    setError(null);
    try {
      await setVisaTypeActive(v.id, next);
      setNotice(next ? '활성화했어요.' : '비활성화했어요.');
      await load();
    } catch (err) {
      setError(adminErrorMessage(err, '상태를 바꾸지 못했어요.'));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="admin-page-wrap">
      <div className="admin-page-head">
        <div>
          <h1 className="admin-page-title">비자 규칙</h1>
          <p className="admin-muted">비자 종류별 단계·할 일·서류·접수 기간을 관리해요. 수정은 신규 등록자에게 바로 적용돼요.</p>
        </div>
        <button type="button" className="btn btn-sm" onClick={() => setCreating(true)}>
          <PlusIcon size={18} />
          <span>새 비자 종류</span>
        </button>
      </div>

      {noticeView}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-panel flush">
        <div className="admin-table-scroll">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col">비자 종류</th>
                <th scope="col">국가</th>
                <th scope="col">상태</th>
                <th scope="col" className="num">
                  할 일 수
                </th>
                <th scope="col" className="num">
                  등록 사용자
                </th>
                <th scope="col">
                  <span className="sr-only">작업</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {items === null ? (
                <tr>
                  <td colSpan={6} className="admin-empty-cell">
                    불러오는 중…
                  </td>
                </tr>
              ) : items.length === 0 ? (
                <tr>
                  <td colSpan={6} className="admin-empty-cell">
                    등록된 비자 종류가 없어요.
                  </td>
                </tr>
              ) : (
                items.map((v) => (
                  <tr key={v.id} className={v.active ? '' : 'inactive'}>
                    <th scope="row">
                      <Link to={`/admin/visa-rules/${v.id}`} className="admin-link">
                        {v.name}
                      </Link>
                      <small className="admin-cell-sub">{v.code}</small>
                    </th>
                    <td>{v.countryName}</td>
                    <td>
                      <ActiveBadge active={v.active} />
                    </td>
                    <td className="num">{v.taskTemplateCount}</td>
                    <td className="num">{v.userVisaCount.toLocaleString()}</td>
                    <td className="nowrap actions">
                      <Link to={`/admin/visa-rules/${v.id}`} className="text-btn">
                        규칙 보기
                      </Link>
                      <button type="button" className="text-btn" disabled={busyId === v.id} onClick={() => void toggle(v)}>
                        {v.active ? '비활성화' : '활성화'}
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {creating && (
        <VisaTypeFormDialog
          onClose={() => setCreating(false)}
          onSaved={() => {
            setNotice('새 비자 종류를 추가했어요. 단계와 할 일을 등록해 주세요.');
            void load();
          }}
        />
      )}
    </div>
  );
}
