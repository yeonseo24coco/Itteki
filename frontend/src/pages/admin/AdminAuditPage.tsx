import { useEffect, useRef, useState } from 'react';
import { fetchAuditLogs, type AuditLog } from '../../api/admin';
import { formatDateTime } from '../../api/community';
import { adminErrorMessage } from '../../components/admin/AdminUi';

const PAGE_SIZE = 30;

/** 대상 유형 필터. 서버가 쓰는 targetType 값과 같다고 가정하고, 모르는 값은 그대로 표시한다 */
const TARGET_TYPES: { value: string; label: string }[] = [
  { value: '', label: '전체' },
  { value: 'SOURCE', label: '공식 문서' },
  { value: 'VISA_TYPE', label: '비자 종류' },
  { value: 'STAGE', label: '단계' },
  { value: 'TASK_TEMPLATE', label: '할 일 템플릿' },
  { value: 'DOCUMENT_TEMPLATE', label: '서류 템플릿' },
  { value: 'PERIOD', label: '접수 기간' },
  { value: 'OFFICE', label: '공관' },
  { value: 'REPORT', label: '신고' },
];
const TYPE_LABEL = Object.fromEntries(TARGET_TYPES.map((t) => [t.value, t.label]));

/** 동작 뱃지 색: 생성 살구색, 수정 기본, 삭제·비활성 빨강, 반영 노랑 */
function actionBadge(action: string) {
  const a = action.toUpperCase();
  if (/DELETE|DEACTIVATE|HIDE/.test(a)) return 'danger';
  if (/APPLY/.test(a)) return 'warn';
  if (/CREATE|ACTIVATE|RESTORE/.test(a)) return 'done';
  return '';
}

export default function AdminAuditPage() {
  const [targetType, setTargetType] = useState('');
  const [items, setItems] = useState<AuditLog[] | null>(null);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const seq = useRef(0);

  useEffect(() => {
    const mySeq = ++seq.current;
    setItems(null);
    setError(null);
    fetchAuditLogs({ targetType: targetType || undefined, page: 0, size: PAGE_SIZE })
      .then((res) => {
        if (mySeq !== seq.current) return;
        setItems(res.items);
        setHasNext(res.hasNext);
        setPage(0);
      })
      .catch((err) => {
        if (mySeq !== seq.current) return;
        setItems([]);
        setHasNext(false);
        setError(adminErrorMessage(err, '변경 이력을 불러오지 못했어요.'));
      });
  }, [targetType]);

  async function loadMore() {
    const next = page + 1;
    const mySeq = seq.current;
    setLoadingMore(true);
    setError(null);
    try {
      const res = await fetchAuditLogs({ targetType: targetType || undefined, page: next, size: PAGE_SIZE });
      if (mySeq !== seq.current) return;
      setItems((prev) => {
        const seen = new Set(prev?.map((l) => l.id));
        return [...(prev ?? []), ...res.items.filter((l) => !seen.has(l.id))];
      });
      setPage(next);
      setHasNext(res.hasNext);
    } catch (err) {
      setError(adminErrorMessage(err, '더 불러오지 못했어요.'));
    } finally {
      setLoadingMore(false);
    }
  }

  return (
    <div className="admin-page-wrap">
      <div className="admin-page-head">
        <div>
          <h1 className="admin-page-title">변경 이력</h1>
          <p className="admin-muted">관리자가 데이터를 바꾼 기록이에요. 최신순으로 보여요.</p>
        </div>
        <label className="admin-inline">
          <span className="admin-muted">대상 유형</span>
          <select value={targetType} onChange={(e) => setTargetType(e.target.value)}>
            {TARGET_TYPES.map((t) => (
              <option key={t.value} value={t.value}>
                {t.label}
              </option>
            ))}
          </select>
        </label>
      </div>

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
                <th scope="col">시각</th>
                <th scope="col">관리자</th>
                <th scope="col">동작</th>
                <th scope="col">대상</th>
                <th scope="col">요약</th>
              </tr>
            </thead>
            <tbody>
              {items === null ? (
                <tr>
                  <td colSpan={5} className="admin-empty-cell">
                    불러오는 중…
                  </td>
                </tr>
              ) : items.length === 0 ? (
                <tr>
                  <td colSpan={5} className="admin-empty-cell">
                    변경 이력이 없어요.
                  </td>
                </tr>
              ) : (
                items.map((l) => (
                  <tr key={l.id}>
                    <td className="nowrap">
                      <time dateTime={l.createdAt}>{formatDateTime(l.createdAt)}</time>
                    </td>
                    <td className="nowrap">{l.adminNickname}</td>
                    <td>
                      <span className={`badge ${actionBadge(l.action)}`}>{l.action}</span>
                    </td>
                    <td className="nowrap">
                      {TYPE_LABEL[l.targetType] ?? l.targetType}
                      {l.targetId !== null && <small className="admin-cell-sub">#{l.targetId}</small>}
                    </td>
                    <td className="wrap">{l.summary}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {hasNext && (
        <div className="load-more">
          <button type="button" className="btn btn-secondary" disabled={loadingMore} onClick={() => void loadMore()}>
            {loadingMore ? '불러오는 중…' : '더 보기'}
          </button>
        </div>
      )}
    </div>
  );
}
