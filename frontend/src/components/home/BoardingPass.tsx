import { Link } from 'react-router';
import type { HomeVisa } from '../../api/home';
import { fetchProfile } from '../../api/profile';
import { fetchTimeline, type Timeline, type UserTask } from '../../api/tasks';
import { ChevronRight } from '../Icons';
import { SectionError, Skeleton } from './SectionParts';
import { useSection, type SectionState } from './useSection';

/** 해와 후지산이 있는 얇은 장식 줄 */
export function FujiBand() {
  return (
    <div className="bp-fuji" aria-hidden="true">
      <svg width={220} height={76} viewBox="0 0 220 76">
        <circle cx={176} cy={24} r={15} fill="var(--blue)" />
        <path d="M14 76 L84 20 Q90 16 96 16 L108 16 Q114 16 120 20 L190 76 Z" fill="var(--fuji)" />
        <path d="M84 20 Q90 16 96 16 L108 16 Q114 16 120 20 L133 30.4 L121 27 L112 34 L102 27 L92 34 L83 27 L71 30.4 Z" fill="#fff" />
      </svg>
    </div>
  );
}

function PlaneIcon() {
  return (
    <svg width={20} height={20} viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
      <path d="M21 16v-2l-8-5V3.5a1.5 1.5 0 0 0-3 0V9l-8 5v2l8-2.5V19l-2 1.5V22l3.500-1 3.5 1v-1.500L13 19v-5.500l8 2.500Z" />
    </svg>
  );
}

/** 출발 ✈ 도착. 도시는 앱이 모르므로 나라까지만 적는다 */
export function Route({ fromSub }: { fromSub?: string | null }) {
  return (
    <div className="bp-route">
      <div className="bp-place">
        <strong>KOR</strong>
        <span>{fromSub ? `한국 · ${fromSub}` : '한국'}</span>
      </div>
      <div className="bp-path">
        <PlaneIcon />
      </div>
      <div className="bp-place to">
        <strong>JPN</strong>
        <span>일본</span>
      </div>
    </div>
  );
}

const isOpen = (t: UserTask) => t.status !== 'DONE' && t.status !== 'SKIPPED';

/** 끝나지 않은 할 일이 있는 첫 단계 */
function currentStage(timeline: Timeline) {
  return timeline.stages.find((s) => s.tasks.some(isOpen))?.name ?? '모두 완료';
}

/** 마감이 가장 급한 할 일. 마감일이 하나도 없으면 첫 번째 남은 할 일 */
function nextTask(timeline: Timeline): UserTask | null {
  const open = timeline.stages.flatMap((s) => s.tasks).filter(isOpen);
  const dated = open.filter((t) => t.daysLeft !== null).sort((a, b) => a.daysLeft! - b.daysLeft!);
  return dated[0] ?? open[0] ?? null;
}

function NextDday({ task }: { task: UserTask }) {
  if (task.daysLeft === null) return <span className="bp-dday none">날짜 미정</span>;
  if (task.overdue) return <span className="badge danger">{-task.daysLeft}일 지남</span>;
  return (
    <span className={`bp-dday ${task.daysLeft <= 7 ? 'soon' : ''}`}>{task.daysLeft === 0 ? 'D-DAY' : `D-${task.daysLeft}`}</span>
  );
}

type TimelineState = SectionState<Timeline>;

function Stub({ visaId, state, onRetry }: { visaId: number; state: TimelineState; onRetry: () => void }) {
  if (state.status === 'loading') return <Skeleton lines={3} label="다음 할 일" />;
  if (state.status === 'error') return <SectionError what="다음 할 일" onRetry={onRetry} />;
  const task = nextTask(state.data);
  return (
    <Link to={`/timeline?visa=${visaId}${task ? `#task-${task.id}` : ''}`} className="bp-next">
      <span className="bp-label">다음 할 일</span>
      {task ? (
        <>
          <NextDday task={task} />
          <strong>{task.title}</strong>
          {task.dueDate && <small>{task.dueDate}까지</small>}
        </>
      ) : (
        <strong>남은 할 일이 없어요</strong>
      )}
      <span className="bp-go">
        타임라인 보기
        <ChevronRight size={16} />
      </span>
    </Link>
  );
}

const STAMP_LIMIT = 6;

function Stamps({ visaId, state, onRetry }: { visaId: number; state: TimelineState; onRetry: () => void }) {
  const documents = state.status === 'ok' ? state.data.stages.flatMap((s) => s.tasks).flatMap((t) => t.documents) : [];
  const prepared = documents.filter((d) => d.status !== 'NOT_READY').length;
  const rest = documents.length - STAMP_LIMIT;

  return (
    <section className="card hm-card" aria-labelledby="bp-stamps-title">
      <div className="hm-head">
        <h2 id="bp-stamps-title" className="hm-title">
          서류 도장
        </h2>
        {state.status === 'ok' && (
          <span className="bp-count">
            <span className="sr-only">준비한 서류 </span>
            <strong>{prepared}</strong> / {documents.length}
          </span>
        )}
      </div>
      {state.status === 'loading' && <Skeleton lines={3} label="서류" />}
      {state.status === 'error' && <SectionError what="서류" onRetry={onRetry} />}
      {state.status === 'ok' &&
        (documents.length === 0 ? (
          <p className="hm-note">챙길 서류가 아직 없어요.</p>
        ) : (
          <ul className="bp-stamps">
            {documents.slice(0, STAMP_LIMIT).map((d) => {
              const done = d.status !== 'NOT_READY';
              return (
                <li key={d.id}>
                  <span className={`bp-stamp ${done ? 'done' : ''}`} aria-hidden="true" lang="ja">
                    {done ? '済' : ''}
                  </span>
                  <span className="bp-stamp-name">{d.name}</span>
                  <span className="sr-only">{done ? '준비 완료' : '미준비'}</span>
                </li>
              );
            })}
          </ul>
        ))}
      <Link to={`/timeline?visa=${visaId}`} className="hm-more">
        {rest > 0 ? `${rest}개 더 · 전체 보기` : '전체 보기'}
        <ChevronRight size={16} />
      </Link>
    </section>
  );
}

/** 탑승권 + 서류 도장. 비자 id를 key로 줘서 비자가 바뀌면 다시 불러온다 */
export default function BoardingPass({ visa }: { visa: HomeVisa }) {
  const timeline = useSection(() => fetchTimeline(visa.id));
  const profile = useSection(fetchProfile);
  const region = profile.state.status === 'ok' ? profile.state.data.residenceRegionLabel : null;

  return (
    <>
      <section className="card bp-ticket" aria-label="나의 탑승권">
        <div className="bp-main">
          <Route fromSub={region} />
          <dl className="bp-facts">
            <div>
              <dt>비자</dt>
              <dd>{visa.visaTypeName}</dd>
            </div>
            <div>
              <dt>출국일</dt>
              <dd>{visa.departureDate ?? <Link to={`/timeline?visa=${visa.id}`}>입력하기</Link>}</dd>
            </div>
            <div>
              <dt>현재 단계</dt>
              <dd>{timeline.state.status === 'ok' ? currentStage(timeline.state.data) : '…'}</dd>
            </div>
          </dl>
        </div>
        <div className="bp-stub">
          <Stub visaId={visa.id} state={timeline.state} onRetry={timeline.reload} />
        </div>
      </section>
      <Stamps visaId={visa.id} state={timeline.state} onRetry={timeline.reload} />
    </>
  );
}
