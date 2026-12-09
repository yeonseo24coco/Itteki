import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router';
import { fetchSources, setSourceActive, type SourceSummary } from '../../api/admin';
import { formatDateTime } from '../../api/community';
import { ActiveBadge, adminErrorMessage, useNotice } from '../../components/admin/AdminUi';
import { PlusIcon, SearchIcon } from '../../components/Icons';

type ActiveFilter = '' | 'true' | 'false';

export default function AdminSourcesPage() {
  const location = useLocation();
  const { setNotice, noticeView } = useNotice();
  const [q, setQ] = useState('');
  const [query, setQuery] = useState('');
  const [active, setActive] = useState<ActiveFilter>('');
  const [items, setItems] = useState<SourceSummary[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);
  const seq = useRef(0);

  // 편집 화면에서 저장하고 돌아오면 안내를 보여 준다
  useEffect(() => {
    const n = (location.state as { notice?: string } | null)?.notice;
    if (n) setNotice(n);
  }, [location.state, setNotice]);

  // 검색어는 입력을 멈추면 반영
  useEffect(() => {
    const t = window.setTimeout(() => setQuery(q.trim()), 350);
    return () => window.clearTimeout(t);
  }, [q]);

  const load = useCallback(async () => {
    const mySeq = ++seq.current;
    setError(null);
    try {
      const res = await fetchSources({ q: query || undefined, active: active === '' ? undefined : active === 'true' });
      if (mySeq === seq.current) setItems(res);
    } catch (err) {
      if (mySeq !== seq.current) return;
      setItems((prev) => prev ?? []);
      setError(adminErrorMessage(err, '문서 목록을 불러오지 못했어요.'));
    }
  }, [query, active]);

  useEffect(() => {
    void load();
  }, [load]);

  async function toggle(s: SourceSummary) {
    const next = !s.active;
    const msg = next
      ? `"${s.title}" 문서를 다시 활성화할까요? AI 답변의 근거로 다시 쓰여요.`
      : `"${s.title}" 문서를 비활성화할까요? AI 답변의 근거에서 빠져요. (삭제되지는 않아요)`;
    if (!window.confirm(msg)) return;
    setBusyId(s.id);
    setError(null);
    try {
      await setSourceActive(s.id, next);
      setNotice(next ? '활성화했어요.' : '비활성화했어요.');
      await load();
    } catch (err) {
      setError(adminErrorMessage(err, '상태를 바꾸지 못했어요.'));
    } finally {
      setBusyId(null);
    }
  }

  const sampleCount = items?.filter((s) => s.sample).length ?? 0;

  return (
    <div className="admin-page-wrap">
      <div className="admin-page-head">
        <div>
          <h1 className="admin-page-title">공식 문서</h1>
          <p className="admin-muted">여기 등록한 본문이 AI Q&A·첨삭 답변의 근거로 쓰여요. 공식 자료를 정확하게 옮겨 주세요.</p>
        </div>
        <Link to="/admin/sources/new" className="btn btn-sm">
          <PlusIcon size={18} />
          <span>새 문서</span>
        </Link>
      </div>

      {sampleCount > 0 && (
        <p className="admin-banner" role="status">
          샘플 문서 {sampleCount}개가 남아 있어요. 공식 자료로 바꿔 주세요.
        </p>
      )}
      {noticeView}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-toolbar">
        <div className="admin-search">
          <SearchIcon size={18} />
          <label htmlFor="src-q" className="sr-only">
            문서 검색
          </label>
          <input id="src-q" type="search" value={q} placeholder="제목·기관 검색" onChange={(e) => setQ(e.target.value)} />
        </div>
        <label className="admin-inline">
          <span className="sr-only">상태</span>
          <select value={active} onChange={(e) => setActive(e.target.value as ActiveFilter)}>
            <option value="">전체 상태</option>
            <option value="true">활성</option>
            <option value="false">비활성</option>
          </select>
        </label>
      </div>

      <div className="admin-panel flush">
        <div className="admin-table-scroll">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col">제목</th>
                <th scope="col">출처 기관</th>
                <th scope="col">비자 종류</th>
                <th scope="col">확인일</th>
                <th scope="col" className="num">
                  글자 수
                </th>
                <th scope="col">상태</th>
                <th scope="col">
                  <span className="sr-only">작업</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {items === null ? (
                <tr>
                  <td colSpan={7} className="admin-empty-cell">
                    불러오는 중…
                  </td>
                </tr>
              ) : items.length === 0 ? (
                <tr>
                  <td colSpan={7} className="admin-empty-cell">
                    조건에 맞는 문서가 없어요.
                  </td>
                </tr>
              ) : (
                items.map((s) => (
                  <tr key={s.id} className={s.active ? '' : 'inactive'}>
                    <th scope="row">
                      <Link to={`/admin/sources/${s.id}`} className="admin-link">
                        {s.title}
                      </Link>
                      {s.sample && <span className="badge warn admin-sample">샘플</span>}
                      <small className="admin-cell-sub" title={formatDateTime(s.updatedAt)}>
                        수정 {formatDateTime(s.updatedAt)}
                      </small>
                    </th>
                    <td>{s.publisher ?? '-'}</td>
                    <td>{s.visaTypeName ?? '공통'}</td>
                    <td className="nowrap">{s.retrievedOn}</td>
                    <td className="num">{s.contentLength.toLocaleString()}</td>
                    <td>
                      <ActiveBadge active={s.active} />
                    </td>
                    <td className="nowrap actions">
                      <Link to={`/admin/sources/${s.id}`} className="text-btn">
                        편집
                      </Link>
                      <button type="button" className="text-btn" disabled={busyId === s.id} onClick={() => void toggle(s)}>
                        {s.active ? '비활성화' : '활성화'}
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
