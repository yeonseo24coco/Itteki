import { Link } from 'react-router';
import type { HomeSummary, HomeTask } from '../../api/home';
import { ChevronRight } from '../Icons';
import Mei, { type MeiMood } from '../Mei';
import { CardHead, MoreLink, SectionError, Skeleton } from './SectionParts';
import type { SectionState } from './useSection';

type Summary = SectionState<HomeSummary>;

function moodOf(s: HomeSummary): MeiMood {
  if (s.upcomingTasks.some((t) => t.overdue)) return 'worried';
  if (s.progress && s.progress.total > 0 && s.progress.closed >= s.progress.total) return 'cheer';
  return 'happy';
}

/** 출국 D-day 문구 (서버의 daysUntilDeparture 그대로) */
function departureText(days: number) {
  if (days > 0) return `D-${days}`;
  if (days === 0) return 'D-DAY';
  return `${-days}일째`;
}

/* ---------------------------------------------------------------- 히어로 */

export function HomeHero({ nickname, summary }: { nickname: string; summary: Summary }) {
  const data = summary.status === 'ok' ? summary.data : null;
  const visa = data?.visa ?? null;
  const days = visa?.daysUntilDeparture ?? null;

  let headline;
  let sub = null;
  if (summary.status === 'loading') {
    headline = (
      <>
        {nickname}님,
        <br />
        <span className="hm-hero-skel" aria-hidden="true" />
      </>
    );
  } else if (visa && days !== null) {
    headline =
      days >= 0 ? (
        <>
          {nickname}님, 출국까지
          <br />
          <em className="hm-dday">{departureText(days)}</em>
        </>
      ) : (
        <>
          {nickname}님, 일본 생활
          <br />
          <em className="hm-dday">{departureText(days)}</em>
        </>
      );
    sub = (
      <p className="hm-hero-sub">
        {visa.countryName} {visa.visaTypeName} · {visa.departureDate} 출국
      </p>
    );
  } else if (visa) {
    headline = (
      <>
        {nickname}님, <em>{visa.visaTypeName}</em>
        <br />
        준비를 시작해 볼까요
      </>
    );
    sub = (
      <p className="hm-hero-sub">
        출국일을 정하면 D-day를 알려 드려요{' '}
        <Link to={`/timeline?visa=${visa.id}`} className="hm-hero-link">
          기준일 입력하기
          <ChevronRight size={14} />
        </Link>
      </p>
    );
  } else {
    headline = (
      <>
        {nickname}님, <em>일본 비자</em> 준비
        <br />
        메이랑 같이 해요
      </>
    );
  }

  const mood: MeiMood = data ? moodOf(data) : 'happy';
  return (
    <section className="hm-hero" aria-label="인사와 출국 D-day">
      <div className="hm-hero-text">
        <h1 className="headline hm-headline">{headline}</h1>
        {sub}
        {summary.status === 'ok' && visa && <span className="hm-status">{visa.statusLabel}</span>}
      </div>
      <div className="hm-hero-mei">
        <span className="hm-twinkle t1" aria-hidden="true" />
        <span className="hm-twinkle t2" aria-hidden="true" />
        <Mei size={104} mood={mood} sparkles />
      </div>
    </section>
  );
}

/* ---------------------------------------------------------------- 진행률 링 */

function Ring({ label, done, total }: { label: string; done: number; total: number }) {
  const pct = total > 0 ? Math.round((done / total) * 100) : 0;
  const r = 22;
  const c = 2 * Math.PI * r;
  return (
    <div className="hm-ring" role="img" aria-label={`${label} ${done}/${total}, ${pct}%`}>
      <svg width={56} height={56} viewBox="0 0 56 56" aria-hidden="true">
        <circle cx={28} cy={28} r={r} fill="none" stroke="#edf1f8" strokeWidth={7} />
        <circle
          cx={28}
          cy={28}
          r={r}
          fill="none"
          stroke="var(--blue)"
          strokeWidth={7}
          strokeLinecap="round"
          strokeDasharray={`${(c * pct) / 100} ${c}`}
          transform="rotate(-90 28 28)"
        />
        <text x={28} y={32} textAnchor="middle" className="hm-ring-pct">
          {pct}%
        </text>
      </svg>
      <span className="hm-ring-text" aria-hidden="true">
        <small>{label}</small>
        <strong>
          {done}
          <span>/{total}</span>
        </strong>
      </span>
    </div>
  );
}

/** 지남 빨강, 7일 이내 노랑, 그 외 파랑 (daysLeft는 서버 계산값) */
function TaskBadge({ task }: { task: HomeTask }) {
  if (task.daysLeft === null) return null;
  if (task.overdue) return <span className="badge danger">{-task.daysLeft}일 지남</span>;
  if (task.daysLeft === 0) return <span className="badge warn">D-DAY</span>;
  return <span className={`badge ${task.daysLeft <= 7 ? 'warn' : ''}`}>D-{task.daysLeft}</span>;
}

/* ---------------------------------------------------------------- 이번 주 할 일 */

export function WeekTasksCard({ summary, onRetry }: { summary: Summary; onRetry: () => void }) {
  if (summary.status === 'loading') {
    return (
      <section className="card hm-card hm-tasks" aria-label="이번 주 할 일">
        <Skeleton lines={4} label="이번 주 할 일" />
      </section>
    );
  }
  if (summary.status === 'error') {
    return (
      <section className="card hm-card hm-tasks" aria-label="이번 주 할 일">
        <SectionError what="준비 현황" onRetry={onRetry} />
      </section>
    );
  }

  const { visa, progress, documents, upcomingTasks } = summary.data;

  // 비자가 없으면 등록 CTA 카드
  if (!visa) {
    return (
      <section className="card hm-card hm-tasks hm-register" aria-labelledby="hm-register-title">
        <div className="hm-register-body">
          <div>
            <p className="eyebrow">첫 단계</p>
            <h2 id="hm-register-title" className="hm-title">
              준비 중인 비자를 등록해 주세요
            </h2>
            <p className="card-sub">워킹홀리데이, 유학 등 비자 종류를 고르면 할 일과 서류가 자동으로 만들어져요.</p>
          </div>
          <Mei size={96} sparkles />
        </div>
        <div className="cta-stack">
          <span className="bubble">날짜는 몰라도 괜찮아요</span>
          <Link to="/visas/new" className="btn btn-block">
            <span>비자 등록하기</span>
            <ChevronRight />
          </Link>
        </div>
      </section>
    );
  }

  return (
    <section className="card hm-card hm-tasks" aria-labelledby="hm-tasks-title">
      <CardHead id="hm-tasks-title" eyebrow={`${visa.countryName} ${visa.visaTypeName}`} title="이번 주 할 일" />

      {(progress || documents) && (
        <div className="hm-rings">
          {progress && <Ring label="할 일 진행" done={progress.closed} total={progress.total} />}
          {documents && <Ring label="서류 준비" done={documents.prepared} total={documents.total} />}
        </div>
      )}

      {upcomingTasks.length === 0 ? (
        <div className="hm-empty">
          <Mei size={56} mood="cheer" />
          <span>
            <strong>이번 주는 여유로워요</strong>
            <small>다가오는 마감이 없어요. 미리 서류를 챙겨 볼까요?</small>
          </span>
        </div>
      ) : (
        <ul className="hm-task-list">
          {upcomingTasks.map((t) => (
            <li key={t.id} className={t.overdue ? 'overdue' : ''}>
              <Link to={`/timeline?visa=${visa.id}#task-${t.id}`} className="hm-task">
                <span className="hm-task-text">
                  <strong>{t.title}</strong>
                  {t.dueDate && <small>{t.dueDate}까지</small>}
                </span>
                <TaskBadge task={t} />
              </Link>
            </li>
          ))}
        </ul>
      )}

      <MoreLink to={`/timeline?visa=${visa.id}`}>타임라인 보기</MoreLink>
    </section>
  );
}
