import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { Link } from 'react-router';
import { fetchAdminDashboard, type AdminDashboard } from '../../api/admin';
import { errorMessage, formatDateTime } from '../../api/community';
import { ChevronRight, RefreshIcon } from '../../components/Icons';

const num = new Intl.NumberFormat('ko-KR');
const fmt = (n: number) => num.format(n);
const usd = (n: number) => `$${n.toFixed(4)}`;

/** 알려진 에이전트 이름은 한국어로, 모르는 값은 그대로 */
const AGENT_LABELS: Record<string, string> = {
  QNA: '비자 Q&A',
  WRITING_REVIEW: '이유서·계획서 첨삭',
  PHRASE: '일본어 표현 만들기',
  REPORT_SUMMARY: '신고 요약',
};

function StatCard({ label, value, sub, to }: { label: string; value: string; sub?: ReactNode; to?: string }) {
  const body = (
    <>
      <span className="stat-label">{label}</span>
      <strong className="stat-value">{value}</strong>
      {sub && <span className="stat-sub">{sub}</span>}
      {to && (
        <span className="stat-chev" aria-hidden="true">
          <ChevronRight size={18} />
        </span>
      )}
    </>
  );
  return to ? (
    <Link to={to} className="admin-panel stat-card link">
      {body}
    </Link>
  ) : (
    <div className="admin-panel stat-card">{body}</div>
  );
}

function AiCard({ ai }: { ai: AdminDashboard['ai'] }) {
  const max = Math.max(1, ...ai.byAgent.map((a) => a.calls));
  const agents = [...ai.byAgent].sort((a, b) => b.calls - a.calls);
  const tokens: [string, number][] = [
    ['입력', ai.inputTokens],
    ['출력', ai.outputTokens],
    ['캐시 읽기', ai.cacheReadTokens],
    ['캐시 생성', ai.cacheCreationTokens],
  ];

  return (
    <section className="admin-panel" aria-labelledby="ai-title">
      <div className="admin-panel-head">
        <h2 id="ai-title" className="admin-panel-title">
          AI 사용량
        </h2>
        <span className="admin-muted">{ai.date} 기준</span>
      </div>

      <div className="ai-kpis">
        <div>
          <span className="stat-label">오늘 호출</span>
          <strong className="stat-value">{fmt(ai.calls)}</strong>
          <span className="stat-sub">
            성공 {fmt(ai.successCalls)} · 시스템 {fmt(ai.systemCalls)}
          </span>
        </div>
        <div>
          <span className="stat-label">추정 비용</span>
          <strong className="stat-value">{usd(ai.estimatedCostUsd)}</strong>
          <span className="stat-sub">토큰 단가 기준 추정치</span>
        </div>
      </div>

      <dl className="token-grid">
        {tokens.map(([label, value]) => (
          <div key={label}>
            <dt>{label} 토큰</dt>
            <dd>{fmt(value)}</dd>
          </div>
        ))}
      </dl>

      <h3 className="admin-subtitle">에이전트별 호출</h3>
      {agents.length === 0 ? (
        <p className="admin-muted">오늘은 아직 호출이 없어요.</p>
      ) : (
        <ul className="bar-list">
          {agents.map((a) => (
            <li key={a.agentType}>
              <span className="bar-label" title={a.agentType}>
                {AGENT_LABELS[a.agentType] ?? a.agentType}
              </span>
              <span className="bar-track" aria-hidden="true">
                <span className="bar-fill" style={{ width: `${(a.calls / max) * 100}%` }} />
              </span>
              <span className="bar-value">{fmt(a.calls)}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function VisaTable({ visas }: { visas: AdminDashboard['visas'] }) {
  const rows = [...visas.byType].sort((a, b) => b.count - a.count);
  return (
    <section className="admin-panel" aria-labelledby="visa-title">
      <div className="admin-panel-head">
        <h2 id="visa-title" className="admin-panel-title">
          비자 종류별 등록
        </h2>
        <span className="admin-muted">총 {fmt(visas.total)}건</span>
      </div>
      {rows.length === 0 ? (
        <p className="admin-muted">등록된 비자가 없어요.</p>
      ) : (
        <table className="admin-table">
          <thead>
            <tr>
              <th scope="col">비자 종류</th>
              <th scope="col" className="num">
                등록 수
              </th>
              <th scope="col" className="num">
                비율
              </th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.name}>
                <th scope="row">{r.name}</th>
                <td className="num">{fmt(r.count)}</td>
                <td className="num">{visas.total > 0 ? `${((r.count / visas.total) * 100).toFixed(1)}%` : '-'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}

export default function AdminDashboardPage() {
  const [data, setData] = useState<AdminDashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await fetchAdminDashboard());
    } catch (err) {
      setError(errorMessage(err, '대시보드를 불러오지 못했어요.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <div className="admin-page-wrap">
      <div className="admin-page-head">
        <div>
          <h1 className="admin-page-title">대시보드</h1>
          {data && <p className="admin-muted">{formatDateTime(data.generatedAt)} 집계</p>}
        </div>
        <button type="button" className="btn btn-secondary btn-sm admin-refresh" disabled={loading} onClick={() => void load()}>
          <RefreshIcon size={18} />
          <span>{loading ? '불러오는 중…' : '새로고침'}</span>
        </button>
      </div>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      {!data ? (
        loading && <p className="loading">불러오는 중…</p>
      ) : (
        <div className={`admin-dashboard ${loading ? 'is-stale' : ''}`} aria-busy={loading}>
          <div className="stat-grid">
            <StatCard label="가입자" value={fmt(data.users.total)} sub={`탈퇴 ${fmt(data.users.withdrawn)}`} />
            <StatCard label="오늘 가입" value={fmt(data.users.todaySignups)} />
            <StatCard label="비자 등록" value={fmt(data.visas.total)} />
            <StatCard
              label="처리 대기 신고"
              value={fmt(data.reports.pendingTargets)}
              sub={`자동 숨김 ${fmt(data.reports.autoHiddenTargets)}`}
              to="/admin/reports"
            />
          </div>
          <div className="admin-columns">
            <AiCard ai={data.ai} />
            <VisaTable visas={data.visas} />
          </div>
        </div>
      )}
    </div>
  );
}
