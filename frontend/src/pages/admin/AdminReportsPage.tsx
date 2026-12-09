import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import {
  fetchAdminReports,
  resolveReport,
  type ReportStatus,
  type ReportedTarget,
  type ResolveAction,
} from '../../api/admin';
import { errorMessage, formatDateTime, type PostStatus } from '../../api/community';
import { useReportReasons } from '../../components/CommunityParts';
import { ChevronRight } from '../../components/Icons';
import Mei from '../../components/Mei';

const PAGE_SIZE = 20;

const TABS: { key: string; label: string; status: ReportStatus }[] = [
  { key: 'pending', label: '대기 중', status: 'PENDING' },
  { key: 'accepted', label: '숨김 확정', status: 'ACCEPTED' },
  { key: 'rejected', label: '문제없음', status: 'REJECTED' },
];

const TARGET_STATUS: Record<PostStatus, { label: string; className: string }> = {
  ACTIVE: { label: '공개 중', className: 'done' },
  HIDDEN: { label: '숨김', className: 'danger' },
  DELETED: { label: '삭제됨', className: 'muted-badge' },
};

const key = (t: ReportedTarget) => `${t.targetType}-${t.targetId}`;

function ReportCard({
  item,
  reasonLabel,
  pending,
  busy,
  onResolve,
}: {
  item: ReportedTarget;
  reasonLabel: (code: string) => string;
  pending: boolean;
  busy: boolean;
  onResolve: (item: ReportedTarget, action: ResolveAction) => void;
}) {
  const status = TARGET_STATUS[item.targetStatus] ?? { label: item.targetStatus, className: 'muted-badge' };
  const isPost = item.targetType === 'POST';
  const reasons = Object.entries(item.reasons).sort((a, b) => b[1] - a[1]);

  return (
    <li className="admin-panel report-card">
      <div className="report-card-head">
        <span className={`badge ${isPost ? '' : 'warn'}`}>{isPost ? '글' : '댓글'}</span>
        <span className="badge danger">신고 {item.reportCount}건</span>
        <span className={`badge ${status.className}`}>{status.label}</span>
        <time className="report-date" dateTime={item.latestReportedAt}>
          최근 {formatDateTime(item.latestReportedAt)}
        </time>
      </div>

      {item.title && <h2 className="report-title">{item.title}</h2>}
      <p className="report-content">
        {item.content ?? <span className="muted">(내용 없음)</span>}
      </p>
      <p className="report-author muted">작성자 {item.authorNickname}</p>

      {reasons.length > 0 && (
        <ul className="report-reason-badges" aria-label="사유별 신고 수">
          {reasons.map(([code, count]) => (
            <li key={code} className="tag">
              {reasonLabel(code)} {count}
            </li>
          ))}
        </ul>
      )}

      {item.details.length > 0 && (
        <details className="report-details">
          <summary>신고자가 남긴 내용 {item.details.length}개</summary>
          <ul>
            {item.details.map((d, i) => (
              <li key={i}>{d}</li>
            ))}
          </ul>
        </details>
      )}

      {item.aiSummary ? (
        <div className="mei-verdict">
          <Mei mood="happy" size={44} />
          <div>
            <strong>메이의 판별</strong>
            <p>{item.aiSummary}</p>
          </div>
        </div>
      ) : (
        <p className="mei-verdict waiting">AI 판별 대기</p>
      )}

      <div className="report-actions">
        <Link to={`/community/${item.postId}`} className="text-btn report-goto">
          {isPost ? '글로 가기' : '댓글이 달린 글로 가기'}
          <ChevronRight size={16} />
        </Link>
        {pending || item.targetStatus !== 'HIDDEN' ? (
          <button
            type="button"
            className="btn btn-danger btn-sm"
            disabled={busy || item.targetStatus === 'DELETED'}
            onClick={() => onResolve(item, 'HIDE')}
          >
            숨김 확정
          </button>
        ) : null}
        {pending || item.targetStatus === 'HIDDEN' ? (
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            disabled={busy || item.targetStatus === 'DELETED'}
            onClick={() => onResolve(item, 'RESTORE')}
          >
            {item.targetStatus === 'HIDDEN' ? '문제없음 · 복구' : '문제없음'}
          </button>
        ) : null}
      </div>
    </li>
  );
}

/** 관리자 콘솔 > 신고 관리. 권한 가드는 AdminGate가 맡는다 */
export default function AdminReportsPage() {
  const { reasons } = useReportReasons();
  const [tab, setTab] = useState(TABS[0]);
  const [items, setItems] = useState<ReportedTarget[] | null>(null);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [busyKey, setBusyKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const seq = useRef(0);
  const status = tab.status;
  const pending = status === 'PENDING';

  useEffect(() => {
    const mySeq = ++seq.current;
    setItems(null);
    setError(null);
    fetchAdminReports(status, 0, PAGE_SIZE)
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
        setError(errorMessage(err, '신고 목록을 불러오지 못했어요.'));
      });
  }, [status]);

  const reasonLabel = (code: string) => reasons?.find((r) => r.code === code)?.label ?? code;

  async function handleLoadMore() {
    const next = page + 1;
    const mySeq = seq.current;
    setLoadingMore(true);
    setError(null);
    try {
      const res = await fetchAdminReports(status, next, PAGE_SIZE);
      if (mySeq !== seq.current) return;
      setItems((prev) => {
        const seen = new Set(prev?.map(key));
        return [...(prev ?? []), ...res.items.filter((t) => !seen.has(key(t)))];
      });
      setPage(next);
      setHasNext(res.hasNext);
    } catch (err) {
      setError(errorMessage(err, '더 불러오지 못했어요.'));
    } finally {
      setLoadingMore(false);
    }
  }

  async function handleResolve(item: ReportedTarget, action: ResolveAction) {
    const what = item.targetType === 'POST' ? '글' : '댓글';
    const question =
      action === 'HIDE'
        ? `이 ${what}을(를) 숨김 확정할까요? 작성자 외에는 볼 수 없게 돼요.`
        : `이 ${what}에 문제가 없다고 처리할까요? 숨겨져 있었다면 다시 공개돼요.`;
    if (!window.confirm(question)) return;
    const k = key(item);
    setBusyKey(k);
    setError(null);
    setNotice(null);
    try {
      await resolveReport(item.targetType, item.targetId, action);
      if (pending) {
        // 처리한 건은 대기 목록에서 빠진다
        setItems((prev) => prev?.filter((t) => key(t) !== k) ?? null);
      } else {
        setItems((prev) =>
          prev?.map((t) => (key(t) === k ? { ...t, targetStatus: action === 'HIDE' ? 'HIDDEN' : 'ACTIVE' } : t)) ?? null,
        );
      }
      setNotice(action === 'HIDE' ? '숨김 확정했어요.' : '문제없음으로 처리했어요.');
    } catch (err) {
      setError(errorMessage(err, '처리하지 못했어요. 잠시 후 다시 시도해 주세요.'));
    } finally {
      setBusyKey(null);
    }
  }

  return (
    <section className="admin-page-wrap admin-reports">
      <div className="admin-page-head">
        <div>
          <h1 className="admin-page-title">신고 관리</h1>
          <p className="admin-muted">신고 3건이 쌓이면 자동으로 숨겨져요. 내용을 확인하고 숨김을 확정하거나 복구해 주세요.</p>
        </div>
      </div>

      <div className="segmented admin-tabs" role="tablist" aria-label="처리 상태">
        {TABS.map((t) => (
          <button
            key={t.key}
            type="button"
            role="tab"
            aria-selected={tab.key === t.key}
            className={tab.key === t.key ? 'on' : ''}
            onClick={() => {
              setTab(t);
              setNotice(null);
            }}
          >
            {t.label}
          </button>
        ))}
      </div>

      {notice && (
        <p className="toast-success" role="status">
          <span className="toast-check" aria-hidden="true">
            ✓
          </span>
          <span>{notice}</span>
        </p>
      )}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      {items === null ? (
        <p className="loading">불러오는 중…</p>
      ) : items.length === 0 ? (
        !error && (
          <div className="admin-panel admin-empty">
            <Mei mood={pending ? 'cheer' : 'sleepy'} size={56} />
            <h2 className="card-title">{pending ? '처리할 신고가 없어요' : '처리한 신고가 없어요'}</h2>
            {pending && <p className="card-sub">커뮤니티가 평화로워요.</p>}
          </div>
        )
      ) : (
        <ul className="report-list">
          {items.map((item) => (
            <ReportCard
              key={key(item)}
              item={item}
              reasonLabel={reasonLabel}
              pending={pending}
              busy={busyKey === key(item)}
              onResolve={handleResolve}
            />
          ))}
        </ul>
      )}

      {hasNext && (
        <div className="load-more">
          <button type="button" className="btn btn-secondary" disabled={loadingMore} onClick={handleLoadMore}>
            {loadingMore ? '불러오는 중…' : '더 보기'}
          </button>
        </div>
      )}
    </section>
  );
}
